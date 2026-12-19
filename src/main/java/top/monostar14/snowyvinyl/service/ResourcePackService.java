package top.monostar14.snowyvinyl.service;

import com.sun.net.httpserver.HttpServer;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.bukkit.entity.Player;
import top.monostar14.snowyvinyl.SnowyVinyl;
import top.monostar14.snowyvinyl.service.SongInfo;
import top.monostar14.snowyvinyl.service.SongLibrary;
import top.monostar14.snowyvinyl.service.SongType;
import top.monostar14.snowyvinyl.util.Messages;

/**
 * 资源包服务：把曲库里的 .ogg 歌曲打包成一个 Minecraft 资源包，
 * 并用 JDK 自带的小 HTTP 服务托管，玩家进服时下发。
 *
 * <p>为什么需要资源包：Minecraft 客户端只能播放"自己资源包里的声音事件"，
 * 不能直接播放服务器上的 ogg 文件。所以流程是：
 * <ol>
 *   <li>把 musics/*.ogg 复制进资源包：{@code assets/snowyvinyl/sounds/music/<id>.ogg}；</li>
 *   <li>生成 {@code assets/snowyvinyl/sounds.json}，为每首歌注册两个声音事件：
 *       {@code snowyvinyl:music.<id>}（菜单点播）和 {@code snowyvinyl:jm.<id>}（唱片机播放，
 *       音量按配置 {@code jukebox.range / 64} 缩小，用来缩短唱片机的可听半径）；
 *       都设置 {@code "stream": true}（长音频必须流式播放，否则会整段载入内存）；</li>
 *   <li>算出 zip 的 SHA-1，玩家进服时调用 {@code player.setResourcePack(url, hash, ...)}；</li>
 *   <li>游戏里用 {@code player.playSound(player, "snowyvinyl:music.<id>", SoundCategory.RECORDS, 1, 1)} 播放。</li>
 * </ol>
 *
 * <p>HTTP 服务的地址必须玩家能访问到：配置项 {@code resource-pack.public-url} 是客户端看到的 URL 前缀，
 * {@code port} 是本插件监听的端口（本机测试 127.0.0.1 即可）。
 */
public final class ResourcePackService {

    /** 资源包命名空间（assets/<namespace>/...），同时是声音 key 的前缀。 */
    public static final String NAMESPACE = "snowyvinyl";

    /** 玩家下载资源包用的路径。 */
    private static final String PACK_PATH = "/snowyvinyl-pack.zip";

    private final SnowyVinyl plugin;

    private HttpServer server;

    /** 当前资源包 zip 的字节与 SHA-1（重建时整体替换，读的时候拿引用即可）。 */
    private volatile byte[] packBytes = new byte[0];
    private volatile byte[] packHash = new byte[0];
    private volatile int oggCount;

    public ResourcePackService(SnowyVinyl plugin) {
        this.plugin = plugin;
    }


    /** 启动：按配置启动内置 HTTP 服务并构建资源包。 */
    public void start() {
        if (plugin.getSettings().packEnabled()) {
            startHttpServer();
        }
        rebuild();
    }

    /** 停服/卸载：关闭内置 HTTP 服务。 */
    public void shutdown() {
        stopHttpServer();
    }

    /** 客户端看到的资源包 URL（public-url 去掉末尾斜杠 + 固定路径）。 */
    public String packUrl() {
        String base = plugin.getSettings().packPublicUrl();
        if (base == null) {
            base = "";
        }
        base = base.trim();
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        return base + PACK_PATH;
    }

    /** 当前资源包里有几首 ogg 歌曲（0 表示没必要下发）。 */
    public int oggCount() {
        return oggCount;
    }

    /**
     * 重新构建资源包（/vinyl import 或 /vinyl reload 后调用）。
     * 构建失败只记录警告，旧的资源包继续用。
     */
    public void rebuild() {
        SongLibrary library = plugin.getSongLibrary();
        if (library == null) {
            return;
        }
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            StringBuilder soundsJson = new StringBuilder("{\n");
            int count = 0;

            try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
                // 1) pack.mcmeta：用 supported_formats 放宽版本范围，避免不同小版本客户端提示"不兼容"
                putEntry(zip, "pack.mcmeta", ("{\n"
                        + "  \"pack\": {\n"
                        + "    \"pack_format\": 75,\n"
                        + "    \"supported_formats\": {\"min_inclusive\": 1, \"max_inclusive\": 75},\n"
                        + "    \"description\": \"SnowyVinyl Music Pack\"\n"
                        + "  }\n"
                        + "}\n").getBytes(StandardCharsets.UTF_8));

                // 唱片机用的音量缩放：原版唱片机固定以音量 4.0 播放（可听半径约 64 格），
                // 客户端按 "16 x 音量" 衰减；把 sounds.json 的音量设成 range/64 就能把可听半径缩到 range 格。
                double jukeboxVolume = Math.max(1.0 / 64.0,
                        Math.min(1.0, plugin.getSettings().jukeboxRange() / 64.0));
                String jukeboxVolumeText = String.format(java.util.Locale.ROOT, "%.4f", jukeboxVolume);

                // 2) 每首 ogg：复制文件 + 在 sounds.json 里注册两个事件
                for (SongInfo song : library.songs()) {
                    if (song.type() != SongType.OGG) {
                        continue;
                    }
                    File file = library.fileOf(song);
                    if (!file.isFile()) {
                        continue;
                    }
                    putEntry(zip, "assets/" + NAMESPACE + "/sounds/music/" + song.id() + ".ogg",
                            Files.readAllBytes(file.toPath()));
                    if (count > 0) {
                        soundsJson.append(",\n");
                    }
                    // 事件 key = music.<id>（菜单点播，原音量）/ jm.<id>（唱片机，按 jukebox.range 缩放音量）
                    // sounds 里的 name 是声音文件路径（相对 sounds/ 目录）
                    soundsJson.append("  \"music.").append(song.id()).append("\": {\n")
                            .append("    \"sounds\": [{\"name\": \"").append(NAMESPACE).append(":music/")
                            .append(song.id()).append("\", \"stream\": true}]\n")
                            .append("  },\n")
                            .append("  \"jm.").append(song.id()).append("\": {\n")
                            .append("    \"sounds\": [{\"name\": \"").append(NAMESPACE).append(":music/")
                            .append(song.id()).append("\", \"stream\": true, \"volume\": ")
                            .append(jukeboxVolumeText)
                            .append(", \"attenuation_distance\": ")
                            .append(String.format(java.util.Locale.ROOT, "%.1f", plugin.getSettings().jukeboxRange()))
                            .append("}]\n")
                            .append("  }");
                    count++;
                }
                soundsJson.append("\n}\n");
                putEntry(zip, "assets/" + NAMESPACE + "/sounds.json",
                        soundsJson.toString().getBytes(StandardCharsets.UTF_8));
            }

            byte[] built = bytes.toByteArray();
            packBytes = built;
            packHash = sha1(built);
            oggCount = count;
            plugin.getLogger().info("资源包已重建：" + count + " 首 ogg，"
                    + (built.length / 1024) + " KB" + (count > 0 ? "，" + packUrl() : ""));
        } catch (IOException e) {
            plugin.getLogger().warning("构建资源包失败: " + e.getMessage());
        }
    }

    private static void putEntry(ZipOutputStream zip, String path, byte[] data) throws IOException {
        zip.putNextEntry(new ZipEntry(path));
        zip.write(data);
        zip.closeEntry();
    }

    private static byte[] sha1(byte[] data) {
        try {
            return MessageDigest.getInstance("SHA-1").digest(data);
        } catch (NoSuchAlgorithmException e) {
            return new byte[0];
        }
    }

    /** 给玩家发送资源包（进服时自动调用，也可以从命令里手动调用）。没有 ogg 歌曲时什么都不做。 */
    public void sendPack(Player player) {
        byte[] current = packBytes;
        if (!plugin.getSettings().packEnabled() || current.length == 0 || oggCount == 0) {
            return;
        }
        // 用 UUID 作为本次下发的标识；hash 用来让客户端判断是否需要重新下载
        player.setResourcePack(UUID.randomUUID(), packUrl(), packHash,
                Messages.parse(plugin.getSettings().packPrompt()), plugin.getSettings().packForce());
    }

    // ------------------------------------------------------------------
    // 内置 HTTP 服务（JDK 自带的 com.sun.net.httpserver，无需任何第三方依赖）
    // ------------------------------------------------------------------

    private void startHttpServer() {
        int port = plugin.getSettings().packPort();
        try {
            server = HttpServer.create(new InetSocketAddress(port), 0);
            server.createContext(PACK_PATH, exchange -> {
                byte[] current = packBytes;
                if (current.length == 0) {
                    exchange.sendResponseHeaders(404, -1);
                    exchange.close();
                    return;
                }
                exchange.getResponseHeaders().add("Content-Type", "application/zip");
                exchange.sendResponseHeaders(200, current.length);
                try (OutputStream out = exchange.getResponseBody()) {
                    out.write(current);
                }
            });
            server.setExecutor(Executors.newFixedThreadPool(2));
            server.start();
            plugin.getLogger().info("资源包 HTTP 服务已启动，监听端口 " + port);
        } catch (IOException e) {
            plugin.getLogger().warning("资源包 HTTP 服务启动失败（端口 " + port + "）: " + e.getMessage());
            server = null;
        }
    }

    private void stopHttpServer() {
        if (server != null) {
            server.stop(0);
            server = null;
        }
    }
}
