<p align="center">
  <img src="hyperion/src/main/resources/assets/hyperion/icon.png" width="82" alt="Hyperion">
</p>

<h1 align="center">Hyperion</h1>

<p align="center">Minecraft 26.3 · Fabric · 客户端模组 · 0.2.0-beta.1</p>

Hyperion 把常用设置、可拖动的 HUD、现代文字排版和音乐灵动岛集中到同一套界面。首次安装可按 **F8** 打开面板，也可以从游戏的「选项」进入。已修改的按键沿用玩家自己的绑定。

![Hyperion 游戏画面与设置预览](docs/preview.jpg)

## 快速开始

在客户端安装 Fabric Loader 和 Fabric API。退出游戏，将构建出的 `hyperion-0.2.0-beta.1.jar` 放入该实例的 `mods` 目录，只保留一份启用的 Hyperion。无需安装到服务端。

| 入口 | 功能 |
| --- | --- |
| 我的收藏 | 收藏设置、搜索选项、编辑快捷键和快捷轮盘 |
| 屏幕信息 | 帧率、状态效果、耐久提醒、昼夜时间、HUD 布局与截图隐私 |
| 界面外观 | 字体、工具提示、液态玻璃、背景、主菜单和地图样式 |
| 音乐岛 | 播放状态、封面、同步歌词、进度与偏移 |

可选联动包括 Prime PT、Xaero’s Minimap、Xaero’s World Map、JEI 和 Jade。请按需另行安装。Hyperion 不分发这些模组的 JAR，也不改写它们的文件。

[完整设置、兼容性与测试说明](hyperion/README.md)

## 从源码构建

在 Windows 上使用 PowerShell 7 和 JDK 25。构建脚本读取本机已启动过的 Minecraft 26.3、Fabric Loader 0.20.1 和 Fabric API 0.166.2+26.3。实例目录需要位于 `.minecraft/versions/` 下，旁边有原版 `26.3` 目录，依赖位于 `.minecraft/libraries/`。

在仓库根目录打开 PowerShell。将下方示例路径替换为自己的安装目录。已经设置好 `JAVA_HOME` 时可跳过第二行。

```powershell
$env:HYPERION_INSTANCE = 'D:\Games\.minecraft\versions\26.3-Fabric-0.20.1'
$env:JAVA_HOME = 'D:\Java\jdk-25'
./hyperion/build.ps1
```

生成的模组位于 `hyperion/build/`。也可以直接向构建脚本传入 `-Instance` 和 `-Jdk`。构建时会检查五份语言资源的键和占位符。

## 验证

```powershell
# 离线歌词逻辑
./testLyrics.ps1

# 在独立客户端里验证文字与工具提示。每次使用新的批次名。
./verify020.ps1 -Batch local1 -Only mte,rim
```

截图检查需要 Python、Pillow 和 NumPy。完整回归需要安装对应的兼容模组。测试使用单独的 `h-*` 目录。仓库中的 `clip341.mp4` 是用于验证视频解码的静音彩条测试片。

## 隐私与第三方组件

设置写入本机 `config/hyperion.properties`。在线歌词默认关闭。主动开启后，只有在播放器和本地均无匹配歌词时，才会使用曲名、歌手和可用的时长请求 LRCLIB。截图隐私模式会停用该请求。

- [Modern UI 与 Modern Text Engine 来源、修改说明及 LGPL 许可](hyperion/src/main/resources/META-INF/licenses/modern-text-engine/NOTICE.txt)
- [Hyperion Sans 字体子集的 OFL 许可](hyperion/src/main/resources/assets/hyperion/ui/OFL.txt)
- [Lucide 图标许可](hyperion/src/main/resources/assets/hyperion/ui/LICENCE-Lucide.txt)

本项目是独立的客户端模组，与上述项目及 Minecraft 官方没有隶属关系。
