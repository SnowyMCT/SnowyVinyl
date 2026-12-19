[English](README.md) | **简体中文**

# SnowyVinyl

把你的音乐带进 Minecraft —— 在菜单里点歌听，或者压成唱片放进唱片机。

SnowyVinyl 会把普通的 `.ogg` 文件变成游戏内的音乐库：放进 `plugins/SnowyVinyl/musics/`，执行 `/vinyl import`，就能在分页歌曲菜单里点播，或者做成自定义唱片放进原版唱片机播放。资源包由插件自己生成并托管，不需要额外安装或部署任何东西——只要有 Paper 1.21.11 就能跑起来。

## 为什么选 SnowyVinyl

- 🎵 **自己的音乐库** —— 一条命令批量导入你收藏的 `.ogg` 曲目。
- 🎧 **两种听法** —— 菜单里点歌直接听，或者手持唱片右键唱片机播放原曲。
- 📦 **零部署资源包** —— 内置资源包 HTTP 服务，玩家进服自动收到。
- 🎛️ **完全可定制** —— 菜单、物品、文字、配色都能改，内置中文/英文语言文件。
- ⚡ **热重载** —— 改完配置、文案或菜单，执行 `/vinyl reload` 即生效。

## 快速开始

1. 把 `.ogg` 文件放进 `plugins/SnowyVinyl/musics/`。
2. 在 `config.yml` 里把 `resource-pack.public-url` 改成玩家能访问到的地址。
3. 执行 `/vinyl import`，自动生成曲库与资源包。
4. `/vinyl menu` 点歌听，或者 `/vinyl disc <id>` 拿唱片后右键唱片机。
   （新导入的歌曲想做成唱片需要重启一次服务器；菜单听歌不需要重启。）
5. `/vinyl settings` 让每个玩家自己决定听歌时是否暂停背景音乐。

## 命令

别名：`/sv`

| 命令 | 作用 | 权限节点 |
|---|---|---|
| `/vinyl help` | 显示命令帮助 | 无 |
| `/vinyl menu` | 打开歌曲菜单 | `snowyvinyl.use` |
| `/vinyl play <id>` | 给自己播放一首歌 | `snowyvinyl.use` |
| `/vinyl stop` | 停止当前播放 | `snowyvinyl.use` |
| `/vinyl disc <id>` | 获取一首歌的唱片 | `snowyvinyl.use` |
| `/vinyl settings` | 打开个人设置 | `snowyvinyl.use` |
| `/vinyl status` | 查看插件、曲库和播放状态 | `snowyvinyl.use` |
| `/vinyl import` | 导入 `musics` 文件夹里的歌曲 | `snowyvinyl.admin` |
| `/vinyl reload` | 重载配置、语言、GUI 与资源包 | `snowyvinyl.admin` |

`snowyvinyl.use` 默认所有玩家可用；`snowyvinyl.admin` 默认仅 OP。

## 须知

- 需要 Paper 1.21.11 与 Java 21，无需任何前置插件。
- 目前只支持 `.ogg`（Vorbis）文件。
- 客户端需要接受资源包，否则听不到声音。
- 原版只在启动时加载唱片机歌曲，所以新歌的唱片在导入后需要重启一次服务器才可用。

## 声明
- 本文使用 AI 工具辅助编写

MIT 许可证 · 作者：SnowyMC & Monostar14
