# Hyperion

![Hyperion · Minecraft 界面自定义模组](docs/Hyperion-06-Landscape.png)

[![Hyperion 0.2.0-beta.4](https://img.shields.io/badge/Hyperion-0.2.0--beta.4-4576D8?style=flat&labelColor=273346)](https://github.com/Minecraft-Spectra-dev/Hyperion/releases/tag/v0.2.0-beta.4)
![Minecraft 26.3 和 26.4.x](https://img.shields.io/badge/Minecraft-26.3%20%7C%2026.4.x-36865D?style=flat&labelColor=273346)
![Fabric](https://img.shields.io/badge/Loader-Fabric-B49259?style=flat&labelColor=273346)
[![LGPL 3.0](https://img.shields.io/badge/License-LGPL--3.0-7662B5?style=flat&labelColor=273346)](LICENSE)

## 交流群群号：1077956280
Hyperion 把常用设置、可拖动的 HUD、现代文字排版和音乐灵动岛集中到同一套界面。首次安装可按 **F8** 打开面板，也可以从游戏的「选项」进入。已修改的按键沿用玩家自己的绑定。

## 快速开始

使用 Java 25 和 Fabric Loader。先安装与游戏版本匹配的 Fabric API，退出游戏后，将下表中对应的一份 JAR 放进客户端实例的 `mods` 目录。升级时停用旧版。无需安装到服务端。

| Minecraft | 下载 | 已测试的 Fabric API |
| --- | --- | --- |
| 26.4.x | [Hyperion beta.4 · mc26.4](https://github.com/Minecraft-Spectra-dev/Hyperion/releases/download/v0.2.0-beta.4/hyperion-0.2.0-beta.4%2Bmc26.4.jar) | 26.4 用 0.169.4，26.4.1 用 0.170.1 |
| 26.3 | [Hyperion beta.4 · mc26.3](https://github.com/Minecraft-Spectra-dev/Hyperion/releases/download/v0.2.0-beta.4/hyperion-0.2.0-beta.4%2Bmc26.3.jar) | 0.166.2 |

| 入口 | 功能 |
| --- | --- |
| 我的收藏 | 收藏设置、搜索选项、编辑快捷键和快捷轮盘 |
| 屏幕信息 | 帧率、状态效果、耐久提醒、昼夜时间、HUD 布局与截图隐私 |
| 游戏辅助 | 0–1500% 伽马、镜头稳定、生命与氧气提醒、传送门换算、低耐久停挖、丢弃确认与背包统计 |
| 界面外观 | 字体、工具提示、液态玻璃、背景、主菜单和地图样式 |
| 音乐岛 | 播放状态、封面、同步歌词、进度与偏移 |

**VoxLumen 光追侧栏**适用于 26.4.x。安装 VoxLumen 后，在「模组设置」或原版「视频设置」中打开侧栏。点击模组卡片或侧栏标题旁的星标，即可从「我的收藏」和快捷轮盘直达。左侧分类栏可独立滚动，调色选项随已安装的版本更新。按住 P 对比画面，按 Esc 放弃预览，点击「应用」保存。

可选联动还包括 Xaero’s Minimap、Xaero’s World Map、JEI 和 Jade。请按需另行安装。Hyperion 不捆绑其他模组，也不改动它们的 JAR。

[完整设置与兼容性说明](hyperion/README.md)

## 从源码构建

在 Windows 上使用 PowerShell 7 和 JDK 25。构建脚本从已启动过的 Fabric 实例读取游戏、Loader 和 Fabric API，按实例版本选择源码。实例位于 `.minecraft/versions/` 下，依赖位于 `.minecraft/libraries/`。支持 PCL 合并式实例和继承原版的实例，后者需要保留对应的原版目录。

在仓库根目录打开 PowerShell。将下方示例路径替换为自己的安装目录。已经设置好 `JAVA_HOME` 时可跳过第二行。

```powershell
$env:HYPERION_INSTANCE = 'D:\Games\.minecraft\versions\26.3-Fabric-0.20.1'
$env:JAVA_HOME = 'D:\Java\jdk-25'
./hyperion/build.ps1
```

生成的模组位于 `hyperion/build/`。也可以直接向构建脚本传入 `-Instance` 和 `-Jdk`。构建时会检查五份语言资源的键和占位符。

## 隐私

设置写入本机 `config/hyperion.properties`。在线歌词默认关闭。主动开启后，只有在播放器和本地均无匹配歌词时，才会使用曲名和歌手请求 LRCLIB。时长留在本机比对。截图隐私模式会停用该请求。

## 许可

Hyperion 自有代码采用 [GNU Lesser General Public License v3.0](LICENSE)（SPDX 标识为 `LGPL-3.0-only`）。可同时查阅 [GNU GPL v3 全文](hyperion/src/main/resources/META-INF/licenses/modern-text-engine/GPL-3.0.txt)。第三方组件保留各自的授权条款。

- [Modern UI 与 Modern Text Engine 来源、修改说明及 LGPL 许可](hyperion/src/main/resources/META-INF/licenses/modern-text-engine/NOTICE.txt)
- [Hyperion Sans 字体子集的 OFL 许可](hyperion/src/main/resources/assets/hyperion/ui/OFL.txt)
- [Lucide 图标许可](hyperion/src/main/resources/assets/hyperion/ui/LICENCE-Lucide.txt)

本项目是独立的客户端模组，与上述项目及 Minecraft 官方没有隶属关系。
