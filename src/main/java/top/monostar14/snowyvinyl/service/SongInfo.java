package top.monostar14.snowyvinyl.service;

/**
 * 曲库里的一首歌（导入时解析出来的元数据，存进 songs.yml）。
 *
 * @param id              唯一 id（也是命令参数、资源包里的声音名；只含小写字母/数字/下划线）
 * @param name            显示名（默认取文件名，NBS 里优先用标题）
 * @param author          作者（NBS 里有；OGG 为空字符串）
 * @param type            播放方式
 * @param fileName        musics 文件夹里的文件名
 * @param durationSeconds 时长（秒）；解析失败时为 0，表示"不知道，靠手动停止"
 */
public record SongInfo(
        String id,
        String name,
        String author,
        SongType type,
        String fileName,
        int durationSeconds) {

    /** 资源包里的声音事件 key，例如 snowyvinyl:music.cat */
    public String soundKey() {
        return "snowyvinyl:music." + id;
    }

    /**
     * 唱片机专用声音事件 key，例如 snowyvinyl:jm.cat。
     * 指向同一个音频文件，只是资源包里的 volume 按 jukebox.range 缩放，用来缩短可听半径。
     */
    public String jukeboxSoundKey() {
        return "snowyvinyl:jm." + id;
    }

    /** 时长格式化成 mm:ss，用于菜单描述。 */
    public String durationText() {
        if (durationSeconds <= 0) {
            return "--:--";
        }
        return String.format("%d:%02d", durationSeconds / 60, durationSeconds % 60);
    }
}
