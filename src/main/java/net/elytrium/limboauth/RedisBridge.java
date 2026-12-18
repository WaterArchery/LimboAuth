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

package net.elytrium.limboauth;

import io.lettuce.core.RedisClient;
import io.lettuce.core.pubsub.RedisPubSubAdapter;
import io.lettuce.core.pubsub.api.async.RedisPubSubAsyncCommands;
import org.json.JSONObject;

public final class RedisBridge {

  private static RedisPubSubAsyncCommands<String, String> asyncRedisConnection;
  private static RedisClient redisClient;

  private RedisBridge() {
  }

  public static void subscribe(LimboAuth plugin) {
    asyncRedisConnection.getStatefulConnection().addListener(new RedisPubSubAdapter<>() {
      @Override
      public void message(String channelName, String message) {
        if (!channelName.equals("chickenbackend")) return;

        JSONObject jsonObject = new JSONObject(message);
        String method = jsonObject.getString("method");
        if (method == null) return;

        if (method.equalsIgnoreCase("auth")) plugin.handleAuth(jsonObject);
        if (method.equalsIgnoreCase("disconnect")) plugin.disconnect(jsonObject);
      }
    });

    asyncRedisConnection.subscribe("chickenbackend");
  }

  public static void publish(String message, String channel) {
    asyncRedisConnection.publish(channel, message);
  }
}
