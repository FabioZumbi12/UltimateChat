/*
 * Copyright (c) 2012-2025 - @FabioZumbi12
 * Last Modified: 16/07/2025 18:07
 *
 * This class is provided 'as-is', without any express or implied warranty. In no event will the authors be held liable for any
 *  damages arising from the use of this class.
 *
 * Permission is granted to anyone to use this class for any purpose, including commercial plugins, and to alter it and
 * redistribute it freely, subject to the following restrictions:
 * 1 - The origin of this class must not be misrepresented; you must not claim that you wrote the original software. If you
 * use this class in other plugins, an acknowledgment in the plugin documentation would be appreciated but is not required.
 * 2 - Altered source versions must be plainly marked as such, and must not be misrepresented as being the original class.
 * 3 - This notice may not be removed or altered from any source distribution.
 *
 * Esta classe é fornecida "como está", sem qualquer garantia expressa ou implícita. Em nenhum caso os autores serão
 * responsabilizados por quaisquer danos decorrentes do uso desta classe.
 *
 * É concedida permissão a qualquer pessoa para usar esta classe para qualquer finalidade, incluindo plugins pagos, e para
 * alterá-lo e redistribuí-lo livremente, sujeito às seguintes restrições:
 * 1 - A origem desta classe não deve ser deturpada; você não deve afirmar que escreveu a classe original. Se você usar esta
 *  classe em um plugin, uma confirmação de autoria na documentação do plugin será apreciada, mas não é necessária.
 * 2 - Versões de origem alteradas devem ser claramente marcadas como tal e não devem ser deturpadas como sendo a
 * classe original.
 * 3 - Este aviso não pode ser removido ou alterado de qualquer distribuição de origem.
 */

package br.net.fabiozumbi12.UltimateChat.Bukkit.jedis;

import br.net.fabiozumbi12.UltimateChat.Bukkit.UCChannel;
import br.net.fabiozumbi12.UltimateChat.Bukkit.UCMessages;
import br.net.fabiozumbi12.UltimateChat.Bukkit.UChat;
import br.net.fabiozumbi12.UltimateChat.Bukkit.util.UCPerms;
import br.net.fabiozumbi12.UltimateChat.Bukkit.util.UChatColor;
import br.net.fabiozumbi12.UltimateFancy.UltimateFancy;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.JedisPool;
import redis.clients.jedis.JedisPoolConfig;
import redis.clients.jedis.exceptions.JedisConnectionException;
import redis.clients.jedis.exceptions.JedisException;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;

public class UCJedisLoader {
    protected HashMap<String, String> tellPlayers = new HashMap<>();
    private JedisPool pool;
    private final String[] channels;
    private final ChatChannel channel;
    private final String thisId;
    private final String ip;
    private final int port;
    private final String auth;
    private final JedisPoolConfig poolCfg;
    private PubSubListener psl;

    public UCJedisLoader(String ip, int port, String auth, List<UCChannel> channels) {
        this.thisId = UChat.get().getUCConfig().getString("jedis.server-id").replace("$", "");
        this.ip = ip;
        this.port = port;
        this.auth = auth;

        channels.add(new UCChannel("generic"));
        channels.add(new UCChannel("tellsend"));
        channels.add(new UCChannel("tellresponse"));

        String[] newChannels = new String[channels.size()];
        for (int i = 0; i < channels.size(); i++) {
            newChannels[i] = channels.get(i).getName().toLowerCase();
        }

        this.channels = newChannels;
        channel = new ChatChannel(newChannels);
        poolCfg = new JedisPoolConfig();
        // Fail fast instead of blocking async chat threads forever when the
        // pool is exhausted (commons-pool2 waits indefinitely by default).
        poolCfg.setMaxWaitMillis(2000);

        //connect
        if (connectPool()) {
            startPubSubListener();

            UChat.get().getUCLogger().info("REDIS conected.");
        }
    }

    protected JedisPool getPool() {
        return this.pool;
    }
    private BukkitTask reconChecker;

    private JedisPool createPool() {
        if (auth == null || auth.isEmpty()) {
            return new JedisPool(poolCfg, ip, port, 0);
        }
        return new JedisPool(poolCfg, ip, port, 0, auth);
    }

    private void startPubSubListener() {
        psl = new PubSubListener();
        new Thread(psl, "UltimateChat PubSub Listener").start();
    }

    private boolean connectPool() {
        if (this.pool == null || this.pool.isClosed()) {
            this.pool = createPool();

            reconChecker = Bukkit.getScheduler().runTaskLaterAsynchronously(UChat.get(), () -> {
                try (Jedis jedis = pool.getResource()) {
                    jedis.ping();
                } catch (JedisConnectionException e) {
                    UChat.get().getUCLogger().info("REDIS connection lost, trying to reconnect...");
                    if (psl != null) psl.poison();
                    if (pool != null) pool.destroy();
                    this.pool = createPool();
                    startPubSubListener();
                }
            }, 600);
        }
        // The pool exists (just created or already open), so the caller can
        // start the PubSub listener. This used to return false right after
        // creating the pool, so the listener never started on first connect.
        return true;
    }

    public void sendTellMessage(CommandSender sender, String tellReceiver, String msg) {
        UltimateFancy fancy = new UltimateFancy(UChat.get());
        fancy.textAtStart(UChatColor.translateAlternateColorCodes(this.thisId));

        //spy
        if (!UCPerms.hasPerm(sender, "uchat.chat-spy.bypass")) {
            for (Player receiver : UChat.get().getServer().getOnlinePlayers()) {
                if (!receiver.getName().equals(tellReceiver) && !receiver.equals(sender) &&
                        UChat.get().isSpy.contains(receiver.getName()) && UCPerms.hasSpyPerm(receiver, "private")) {
                    String spyformat = UChat.get().getUCConfig().getString("general.spy-format");
                    UCChannel tellChannel = new UCChannel("tell");
                    spyformat = spyformat.replace("{channel}", tellChannel.getName())
                            .replace("{ch-name}", tellChannel.getName())
                            .replace("{ch-alias}", tellChannel.getAlias())
                            .replace("{output}", UChatColor.stripColor(UCMessages.sendMessage(sender, tellReceiver, msg, tellChannel).toOldFormat()));
                    receiver.sendMessage(UChatColor.translateAlternateColorCodes(spyformat));
                }
            }
        }

        fancy.appendString(UCMessages.sendMessage(sender, tellReceiver, msg, new UCChannel("tell")).toJson());
        tellPlayers.put(tellReceiver, sender.getName());

        if (Arrays.asList(channels).contains("tellsend")) {
            Bukkit.getScheduler().runTaskAsynchronously(UChat.get(), () -> {
                Jedis jedis = pool.getResource();
                try {
                    jedis.publish("tellsend", thisId + "$" + tellReceiver + "$" + fancy.toJson());
                } catch (JedisConnectionException e) {
                    e.printStackTrace();
                }
            });
        }
    }

    public void sendRawMessage(UltimateFancy value) {
        if (Arrays.asList(channels).contains("generic")) {
            Bukkit.getScheduler().runTaskAsynchronously(UChat.get(), () -> {
                Jedis jedis = pool.getResource();
                try {
                    jedis.publish("generic", thisId + "$" + value.toJson());
                } catch (JedisConnectionException e) {
                    e.printStackTrace();
                }
            });
        }
    }

    public void sendMessage(String channel, UltimateFancy value) {

        if (Arrays.asList(channels).contains(channel)) {
            Bukkit.getScheduler().runTaskAsynchronously(UChat.get(), () -> {
                Jedis jedis = pool.getResource();
                try {
                    jedis.publish(channel, thisId + "$" + value.toJson());
                } catch (JedisConnectionException e) {
                    e.printStackTrace();
                }
            });
        }
    }

    public void closePool() {
        UChat.get().getUCLogger().info("Closing REDIS...");
        if (psl != null) psl.poison();
        if (pool != null) pool.destroy();
        if (reconChecker != null) reconChecker.cancel();
        UChat.get().getUCLogger().info("REDIS closed.");
    }

    private class PubSubListener implements Runnable {

        private PubSubListener() {
        }

        @Override
        public void run() {
            // subscribe() blocks until unsubscribe; closing the Jedis after
            // it returns hands the connection back to the pool.
            try (Jedis rsc = pool.getResource()) {
                rsc.subscribe(channel, channels);
            } catch (JedisException | ClassCastException ignored) {
            }
        }

        private void poison() {
            try {
                channel.unsubscribe();
            } catch (Exception ignored) {
            }
        }
    }
}