/*
 * Copyright (C) 2021 - 2025 Elytrium
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package net.elytrium.limboauth.handler;

import com.velocitypowered.api.network.ProtocolVersion;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.proxy.protocol.ProtocolUtils;
import com.velocitypowered.proxy.protocol.StateRegistry;
import com.velocitypowered.proxy.protocol.packet.DialogShowPacket;
import com.velocitypowered.proxy.protocol.packet.ServerboundCustomClickActionPacket;
import com.velocitypowered.proxy.protocol.packet.chat.ComponentHolder;
import io.netty.buffer.ByteBuf;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;

import net.elytrium.commons.utils.reflection.ReflectionException;
import net.elytrium.limboapi.api.Limbo;
import net.elytrium.limboapi.api.player.LimboPlayer;
import net.elytrium.limboapi.api.protocol.PacketDirection;
import net.elytrium.limboapi.api.protocol.packets.PacketMapping;
import net.elytrium.limboauth.Settings;
import net.kyori.adventure.nbt.BinaryTag;
import net.kyori.adventure.nbt.BinaryTagIO;
import net.kyori.adventure.nbt.BinaryTagTypes;
import net.kyori.adventure.nbt.CompoundBinaryTag;
import net.kyori.adventure.nbt.ListBinaryTag;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextReplacementConfig;
import org.checkerframework.checker.nullness.qual.Nullable;

public final class AuthDialog {

    public static final String LOGIN = "limboauth:login";
    public static final String REGISTER = "limboauth:register";
    public static final String REGISTER_PASSWORD = "limboauth:register_password";
    public static final String REGISTER_EMAIL = "limboauth:register_email";
    public static final String TOTP = "limboauth:totp";
    public static final String PASSWORD = "password";
    public static final String EMAIL = "email";
    public static final String CODE = "code";

    private static final int[][] PACKET_IDS = {
            {771, 0x85, 0x41},
            {772, 0x85, 0x41},
            {773, 0x8A, 0x41},
            {774, 0x8A, 0x41},
            {775, 0x8C, 0x44},
            {776, 0x8C, 0x44},
            {777, 0x8F, 0x44}
    };
    private static final int INPUT_MAX_LENGTH = 256;
    private static final int WIDTH = 200;
    private static final Locale TURKISH = Locale.forLanguageTag("tr");
    private static final String LETTERS = "abcçdefgğhıijklmnoöpqrsştuüvwxyz";
    private static final String SMALL_CAPS = "ᴀʙᴄᴄᴅᴇғɢɢʜɪɪᴊᴋʟᴍɴᴏᴏᴘǫʀssᴛᴜᴜᴠᴡxʏᴢ";
    private static final TextReplacementConfig SMALL_CAPS_REPLACEMENT = TextReplacementConfig.builder()
            .match("\\p{L}+")
            .replacement((match, builder) -> builder.content(toSmallCaps(match.group())))
            .build();
    private static final TextReplacementConfig PLAIN_REPLACEMENT = TextReplacementConfig.builder()
            .match("\\p{L}*[ᴀ-ᴢʙғɢʜɪʟɴǫʀʏ]\\p{L}*")
            .replacement((match, builder) -> builder.content(toPlain(match.group())))
            .build();

    @Nullable
    private static volatile MethodHandle nbtSetter;

    private AuthDialog() {
    }

    public static void register(Limbo limbo) throws ReflectiveOperationException {
        nbtSetter = null;
        MethodHandle setter = MethodHandles.privateLookupIn(DialogShowPacket.class, MethodHandles.lookup())
                .findSetter(DialogShowPacket.class, "nbt", BinaryTag.class);

        for (int[] ids : PACKET_IDS) {
            ProtocolVersion version = ProtocolVersion.getProtocolVersion(ids[0]);
            if (version == ProtocolVersion.UNKNOWN) continue;

            limbo.registerPacket(PacketDirection.CLIENTBOUND, DialogShowPacket.class, () -> new DialogShowPacket(StateRegistry.PLAY),
                    new PacketMapping[]{new PacketMapping(ids[1], version, version, false)});
            limbo.registerPacket(PacketDirection.SERVERBOUND, ServerboundCustomClickActionPacket.class, ServerboundCustomClickActionPacket::new,
                    new PacketMapping[]{new PacketMapping(ids[2], version, version, false)});
        }

        nbtSetter = setter;
    }

    public static boolean isSupported(Player player) {
        int protocol = player.getProtocolVersion().getProtocol();
        return nbtSetter != null && Settings.IMP.MAIN.ENABLE_DIALOG && Arrays.stream(PACKET_IDS).anyMatch(ids -> ids[0] == protocol);
    }

    public static void show(LimboPlayer player, boolean bedrock, String action, Component title, @Nullable Component info, @Nullable Component notice,
                            List<Map.Entry<String, Component>> inputs) {
        DialogShowPacket packet = new DialogShowPacket(StateRegistry.PLAY);
        try {
            nbtSetter.invokeExact(packet, (BinaryTag) build(player.getProxyPlayer().getProtocolVersion(), bedrock, action, title, info, notice, inputs));
        } catch (Throwable throwable) {
            throw new ReflectionException(throwable);
        }

        player.writePacketAndFlush(packet);
    }

    public static CompoundBinaryTag build(ProtocolVersion version, boolean bedrock, String action, Component title, @Nullable Component info,
                                          @Nullable Component notice, List<Map.Entry<String, Component>> inputs) {
        ListBinaryTag.Builder<CompoundBinaryTag> bodyTags = ListBinaryTag.builder(BinaryTagTypes.COMPOUND);
        Stream.of(bedrock ? null : info, notice).filter(Objects::nonNull).forEach(message -> bodyTags.add(CompoundBinaryTag.builder()
                .putString("type", "minecraft:plain_message")
                .put("contents", toTag(version, bedrock, message))
                .build()));

        ListBinaryTag.Builder<CompoundBinaryTag> inputTags = ListBinaryTag.builder(BinaryTagTypes.COMPOUND);
        inputs.forEach(input -> inputTags.add(CompoundBinaryTag.builder()
                .putString("type", "minecraft:text")
                .putString("key", input.getKey())
                .put("label", toTag(version, bedrock, input.getValue()))
                .putInt("width", WIDTH)
                .putInt("max_length", INPUT_MAX_LENGTH)
                .build()));

        CompoundBinaryTag button = CompoundBinaryTag.builder()
                .put("label", toTag(version, bedrock, title))
                .putInt("width", WIDTH)
                .put("action", CompoundBinaryTag.builder()
                        .putString("type", "minecraft:dynamic/custom")
                        .putString("id", action)
                        .build())
                .build();

        CompoundBinaryTag.Builder dialog = CompoundBinaryTag.builder()
                .put("title", toTag(version, bedrock, title))
                .put("body", bodyTags.build())
                .put("inputs", inputTags.build());

        if (bedrock)
            return dialog.putString("type", "minecraft:notice")
                    .putBoolean("can_close_with_escape", false)
                    .put("action", button)
                    .build();

        return dialog.putString("type", "minecraft:multi_action")
                .putInt("columns", 1)
                .put("actions", ListBinaryTag.builder(BinaryTagTypes.COMPOUND).add(button).build())
                .build();
    }

    public static Map.@Nullable Entry<String, CompoundBinaryTag> read(ServerboundCustomClickActionPacket packet, ProtocolVersion version) {
        ByteBuf content = packet.content();
        String action = ProtocolUtils.readString(content);
        ProtocolUtils.readVarInt(content);
        return ProtocolUtils.readBinaryTag(content, version, BinaryTagIO.reader()) instanceof CompoundBinaryTag payload ? Map.entry(action, payload) : null;
    }

    @Nullable
    public static String toCommand(String action, CompoundBinaryTag payload, @Nullable String password) {
        return switch (action) {
            case LOGIN -> Settings.IMP.MAIN.LOGIN_COMMAND.get(0) + " " + payload.getString(PASSWORD);
            case REGISTER -> Settings.IMP.MAIN.REGISTER_COMMAND.get(0) + " " + payload.getString(PASSWORD) + " " + payload.getString(EMAIL);
            case REGISTER_EMAIL -> password == null ? null : Settings.IMP.MAIN.REGISTER_COMMAND.get(0) + " " + password + " " + payload.getString(EMAIL);
            case TOTP -> Settings.IMP.MAIN.TOTP_COMMAND.get(0) + " " + payload.getString(CODE);
            default -> null;
        };
    }

    private static BinaryTag toTag(ProtocolVersion version, boolean bedrock, Component component) {
        return new ComponentHolder(version, component.replaceText(bedrock ? PLAIN_REPLACEMENT : SMALL_CAPS_REPLACEMENT)).getBinaryTag();
    }

    private static String toSmallCaps(String text) {
        return mapLetters(text.toLowerCase(TURKISH), LETTERS, SMALL_CAPS);
    }

    private static String toPlain(String text) {
        return mapLetters(text, SMALL_CAPS, LETTERS).toUpperCase(TURKISH);
    }

    private static String mapLetters(String text, String from, String to) {
        StringBuilder result = new StringBuilder(text.length());
        for (char character : text.toCharArray()) {
            int index = from.indexOf(character);
            result.append(index == -1 ? character : to.charAt(index));
        }

        return result.toString();
    }
}
