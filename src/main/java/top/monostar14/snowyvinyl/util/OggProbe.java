package top.monostar14.snowyvinyl.util;

import java.io.IOException;
import java.io.RandomAccessFile;

/**
 * 极简 Ogg Vorbis 解析：只读两样东西——采样率（来自文件头的 Vorbis 标识头）
 * 和最后一页的 granule position，用来算歌曲时长。
 *
 * <p>为什么要自己算：插件不依赖外部工具（ffmpeg/ffprobe），而 Ogg 是流式容器，
 * 时长 = 最后一个音频页的 granule（总采样数） / 采样率。
 *
 * <p>解析失败返回 0（调用方当作"时长未知"处理，不影响播放）。
 */
public final class OggProbe {

    private OggProbe() {
    }

    /**
     * 读取 .ogg 文件时长（秒）。
     *
     * @return 时长（向上取整的秒数）；不是合法 Ogg Vorbis 或读取失败时返回 0
     */
    public static int durationSeconds(java.io.File file) {
        try (RandomAccessFile raf = new RandomAccessFile(file, "r")) {
            long length = raf.length();
            if (length < 64) {
                return 0;
            }

            // 1) 文件头：在开头 16KB 里找 Vorbis 标识头（0x01 + "vorbis"）
            int headSize = (int) Math.min(16384, length);
            byte[] head = new byte[headSize];
            raf.seek(0);
            raf.readFully(head);
            int sampleRate = 0;
            int channels = 0;
            for (int i = 0; i + 16 <= headSize; i++) {
                if (head[i] == 0x01
                        && head[i + 1] == 'v' && head[i + 2] == 'o' && head[i + 3] == 'r'
                        && head[i + 4] == 'b' && head[i + 5] == 'i' && head[i + 6] == 's') {
                    // 布局：0x01 "vorbis" | version(4) | channels(1) | sampleRate(4 LE)
                    channels = head[i + 11] & 0xFF;
                    sampleRate = leInt(head, i + 12);
                    break;
                }
            }
            if (sampleRate <= 0 || channels <= 0) {
                return 0;
            }

            // 2) 文件尾：从末尾找最后一个 "OggS" 页，取 granule position（偏移 6 开始的 8 字节小端）
            int tailSize = (int) Math.min(65536, length);
            byte[] tail = new byte[tailSize];
            raf.seek(length - tailSize);
            raf.readFully(tail);
            for (int i = tailSize - 4; i >= 0; i--) {
                if (tail[i] == 'O' && tail[i + 1] == 'g' && tail[i + 2] == 'g' && tail[i + 3] == 'S') {
                    if (i + 14 > tailSize) {
                        continue;
                    }
                    long granule = leLong(tail, i + 6);
                    if (granule <= 0) {
                        continue; // 有些页的 granule 是 -1（无数据页），继续往前找
                    }
                    long seconds = (granule + sampleRate - 1) / sampleRate;
                    return seconds > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) seconds;
                }
            }
        } catch (IOException excluded) {
            // 读取失败按未知时长处理
        }
        return 0;
    }

    private static int leInt(byte[] b, int off) {
        return (b[off] & 0xFF) | ((b[off + 1] & 0xFF) << 8)
                | ((b[off + 2] & 0xFF) << 16) | ((b[off + 3] & 0xFF) << 24);
    }

    private static long leLong(byte[] b, int off) {
        long v = 0;
        for (int i = 7; i >= 0; i--) {
            v = (v << 8) | (b[off + i] & 0xFFL);
        }
        return v;
    }
}
