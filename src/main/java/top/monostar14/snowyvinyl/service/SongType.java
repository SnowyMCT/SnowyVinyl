package top.monostar14.snowyvinyl.service;

/**
 * 歌曲的播放方式。
 */
public enum SongType {

    /** .ogg 文件：打包进插件生成的资源包，通过自定义声音事件直接播放（原曲音质）。 */
    OGG("资源包");

    private final String label;

    SongType(String label) {
        this.label = label;
    }

    /** 菜单里展示的类型名。 */
    public String label() {
        return label;
    }
}
