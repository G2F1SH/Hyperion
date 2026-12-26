# Hyperion

![Hyperion · Minecraft 界面自定义模组](docs/Hyperion-06-Landscape.png)

[![Hyperion 0.2.0-beta.2](https://img.shields.io/badge/Hyperion-0.2.0--beta.2-4576D8?style=flat&labelColor=273346)](https://github.com/Minecraft-Spectra-dev/Hyperion/releases/tag/v0.2.0-beta.2)
[![LGPL 3.0](https://img.shields.io/badge/License-LGPL--3.0-7662B5?style=flat&labelColor=273346)](LICENSE)

## 交流群群号：1077956280
Hyperion 把常用设置、可拖动的 HUD、现代文字排版和音乐灵动岛集中到同一套界面。首次安装可按 **F8** 打开面板，也可以从游戏的「选项」进入。已修改的按键沿用玩家自己的绑定。

## 快速开始

在 Minecraft 26.3 客户端安装 Fabric Loader 和 Fabric API，使用 Java 25。退出游戏，将 [hyperion-0.2.0-beta.2.jar](https://github.com/Minecraft-Spectra-dev/Hyperion/releases/download/v0.2.0-beta.2/hyperion-0.2.0-beta.2.jar) 放入该实例的 `mods` 目录，只保留一份启用的 Hyperion。无需安装到服务端。

| 入口 | 功能 |
| --- | --- |
| 我的收藏 | 收藏设置、搜索选项、编辑快捷键和快捷轮盘 |
| 屏幕信息 | 帧率、状态效果、耐久提醒、昼夜时间、HUD 布局与截图隐私 |
| 游戏辅助 | 0–1500% 伽马、镜头稳定、生命与氧气提醒、传送门换算、低耐久停挖、丢弃确认与背包统计 |
| 界面外观 | 字体、工具提示、液态玻璃、背景、主菜单和地图样式 |
| 音乐岛 | 播放状态、封面、同步歌词、进度与偏移 |

可选联动包括 Prime PT、Xaero’s Minimap、Xaero’s World Map、JEI 和 Jade。请按需另行安装。Hyperion 不分发这些模组的 JAR，也不改写它们的文件。

[完整设置与兼容性说明](hyperion/README.md)

## 从源码构建

在 Windows 上使用 PowerShell 7 和 JDK 25。构建脚本读取本机已启动过的 Minecraft 26.3、Fabric Loader 0.20.1 和 Fabric API 0.166.2+26.3。实例目录需要位于 `.minecraft/versions/` 下，旁边有原版 `26.3` 目录，依赖位于 `.minecraft/libraries/`。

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
