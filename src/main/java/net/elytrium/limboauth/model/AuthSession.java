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

package net.elytrium.limboauth.model;

import com.j256.ormlite.field.DatabaseField;
import com.j256.ormlite.table.DatabaseTable;

import java.util.Locale;

@DatabaseTable(tableName = "AuthSessions")
public class AuthSession {

    public static final String LOWERCASE_NICKNAME_FIELD = "username";
    public static final String NICKNAME_FIELD = "realname";
    public static final String IP_FIELD = "ip";
    public static final String CREATED_AT_FIELD = "createdAt";

    @DatabaseField(id = true, canBeNull = false, columnName = LOWERCASE_NICKNAME_FIELD)
    private String lowercaseNickname;

    @DatabaseField(canBeNull = false, columnName = NICKNAME_FIELD)
    private String nickname;

    @DatabaseField(canBeNull = false, columnName = IP_FIELD)
    private String ip;

    @DatabaseField(canBeNull = false, columnName = CREATED_AT_FIELD)
    private long createdAt;

    public AuthSession() {

    }

    public AuthSession(String nickname, String ip, long createdAt) {
        this.nickname = nickname;
        this.lowercaseNickname = nickname.toLowerCase(Locale.ROOT);
        this.ip = ip;
        this.createdAt = createdAt;
    }

    public String getLowercaseNickname() {
        return this.lowercaseNickname;
    }

    public String getNickname() {
        return this.nickname;
    }

    public String getIP() {
        return this.ip;
    }

    public long getCreatedAt() {
        return this.createdAt;
    }

    public boolean isExpired(long duration) {
        return this.createdAt + duration <= System.currentTimeMillis();
    }
}
