# VoxLumen 菜单接入

Hyperion 的 26.4.x 客户端支持五种元素。一级菜单显示在面板左侧，二级菜单对应页内可折叠分组。每组包含开关、数值滑块和多选项，顺序取自 VoxLumen。只有一个与标签同名的分组时，侧栏直接展示控件。一级菜单下的独立控件与二级菜单可以交错排列。

左栏最多同时显示九个分类，超出后可以独立滚动。只有一个分类时会隐藏左栏。可在一级菜单的翻译键后加 `.short` 提供短名称，例如 `voxlumen.page.quality.short`。未提供时会使用内置短名称或原名称。完整名称可在悬停时查看。

## 当前接入方式

收藏夹和快捷轮盘共用 `voxlumen` 入口，每次打开都重新读取当前菜单。星标只更新 Hyperion 偏好，VoxLumen 的预览、重置和应用独立处理。0.1.6 和 0.1.7 的调色页沿用原生菜单发现机制，`grading.exposureTenths` 在界面中按十分之一 EV 显示，配置和预览保留原始整数。

分栏版 VoxLumen 可以直接使用。Hyperion 打开侧栏时，在客户端线程上创建独立的设置页，读取 `voxlumen.page.*` 分类、原生循环按钮、滑块和翻译键。所有页面共用一个草稿。选项使用真实存储值，采样的第三项可以是 4。水波和云层等嵌套配置按完整路径区分。没有分类页的旧版使用 [兼容布局](../hyperion/src/mc26.4/resources/assets/hyperion/compat/voxlumen.json) 和该版本的配置解析器。无效或无法安全识别的参数不会写入。无法建立侧栏时保留原生设置页。

继续使用当前 `SettingsScreen` 时，请保持分类按钮的翻译键为 `voxlumen.page.<页面 ID>`，循环按钮名称为 `voxlumen.<属性名>`，滑块提供 `key`、`min`、`max`、`step` 和 `unit`。布尔循环按钮显示为开关，其他循环按钮显示为一组选一的选项。若更换原生组件、增加可同时勾选的集合或需要精确指定哪些设置可以预览，建议使用下面的描述文件。

## 可选的显式描述

若要独立于原生界面实现，可由 VoxLumen 在自己的 JAR 中提供 UTF-8 文件 `assets/voxlumen/hyperion/settings.json`。这是 Hyperion 提供的可选接口。已有分栏版无需添加文件。提供后，此文件优先于原生控件发现，按数组顺序列出要开放的全部设置。服务器资源包不能覆盖它。

```json
{
  "version": 1,
  "menus": [
    {
      "id": "render",
      "label": "voxlumen.page.quality",
      "groups": [
        {
          "id": "tracing",
          "label": "voxlumen.lighting",
          "options": [
            {"id": "handLighting", "type": "toggle", "label": "voxlumen.handLighting", "preview": true},
            {"id": "bounces", "type": "slider", "label": "voxlumen.bounces", "min": 1, "max": 5, "step": 1, "preview": true},
            {"id": "samples", "type": "choice", "label": "voxlumen.samples", "values": [1, 2, 4], "preview": true}
          ]
        }
      ]
    }
  ]
}
```

| 字段 | 约定 |
| --- | --- |
| `id` | 一级菜单 ID 唯一，二级菜单 ID 在所属页面内唯一。控件 ID 对应 `dev.voxlumen.Config` 的 record 组件路径，如 `clouds.height`，每个路径只绑定一次 |
| `label`、`hint` | 名称与控件的可选悬停说明使用游戏语言文件中的翻译键。缺省说明使用 `voxlumen.hint.<id>`。二级菜单的 `label` 为 `""` 时，按原顺序直接展示这一段控件 |
| `toggle` | 绑定布尔值 |
| `slider` | 数值类型，指定有限的 `min`、`max` 和正数 `step`，可附加 `unit`。步长以最小值为起点，支持负值和小数 |
| `choice` | 单值字段单选，`List<T>` 或 `Set<T>` 字段可同时选中多项。枚举可省略 `values`。其余使用值数组，或逐项写成 `{"value": 2, "label": "voxlumen.strength.2", "hint": "voxlumen.hint.denoise"}`。枚举存储常量名 |
| `preview` | 默认关闭。显式开启后在世界内将草稿临时提供给渲染器。只给可热切换的参数开启 |
| `titleOnly` | 默认关闭。仅允许在主菜单操作时启用此标记，适用于进入世界时分配的资源 |

## 配置生命周期

保留公开的 `Config.current()`、`Config.defaults()`、`Config.apply(Config)` 静态方法和公开的 record 构造器。默认值以 `defaults()` 为准。分栏版通过 `properties()` 和 `parse(Properties)` 对应存储属性与嵌套字段。点击应用时先移除预览，再读取当前配置，仅合并修改过的字段并调用一次 `apply`。取消或离开页面时清理预览。保存抛出异常或返回 `false` 时，侧栏保留草稿以便重试。
