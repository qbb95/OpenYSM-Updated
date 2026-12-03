# OpenYSM Minecraft 1.21.1 移植记录

## 构建基线

- `port/mc-1.21.1` 以 OpenYSM `2.6.8.1`（`f898c85`）为基线，产物版本为 `2.6.8.1-mc1.21.1`，Minecraft 约束为 `=1.21.1`。
- 构建使用 Java 21、Fabric Loader `0.19.2`、Fabric API `0.102.0+1.21.1`、Architectury `13.0.8`、Cardinal Components `6.1.1` 与 Forge Config API Port（Modrinth 版本 ID `ZlbHFjxE`）。Iris 编译依赖为 `1.8.1+1.21.1-fabric`。
- 在仓库根目录运行 `./gradlew.bat :fabric:build`。成品为 `fabric/build/libs/openysm-fabric-2.6.8.1-mc1.21.1.jar`。在 Java 21、Minecraft 1.21.1 的 Fabric 实例中将成品放入 `mods`，同一实例仅保留一份 `yes_steve_model`。模组声明 Fabric Loader `>=0.17.0`，客户端与专服回归均使用 `0.20.1`。

## 版本依据与适配

- [Mojang 的 1.21.1 发布说明](https://www.minecraft.net/en-us/article/minecraft-java-edition-1-21-1)将该版本定义为 1.21 的修复更新。签名以 [Mojang 1.21.1 映射](https://piston-data.mojang.com/v1/objects/2244b6f072256667bcd9a73df124d6c58de77992/client.txt)及 Loom 的 named JAR 为准。实体渲染状态重构发生于 [1.21.2](https://fabricmc.net/2024/10/14/1212.html)。同仓库的 `1953cf57` 提供历史 1.21.1 实现对照。
- 实体与物品渲染改用 1.21.1 的即时缓冲，恢复第一人称手臂、模型预览、肩部实体及 RealCamera 捕获所需的版本接口。
- 使用 1.21.1 的纹理 ID、GL 状态及 GUI 输入签名，保留 GPU 路径及 CPU 回退、经典与现代模型界面和动画轮盘。
- 迁移动画查询、模型传输回调及 CCA 读写签名，保持已有模型 ID、网络消息和持久化键。

## 实机回归

- `runs/loader-minimum` 从 Fabric 官方元数据获取 Loader `0.17.0` 的库并校验 SHA-1。`runs/loader-minimum-final` 用最终 JAR 复测。最低声明版本下专服成功启动，真实客户端连接后完成模型同步，第三人称模型显示正常，双方正常退出。

- 隔离用例位于工作区 `temp/openysm-port-1211-qa`。基准独服使用 Java 21.0.12 与 Fabric Loader 0.20.1 已启动，仅绑定 `127.0.0.1:25572`，可正常保存退出。
- NVIDIA OpenGL 4.3 离屏环境已编译并链接骨骼、饼图及模糊着色器。隔离客户端通过测试 JVM agent 请求 OpenGL 4.3，捕获第三人称画面并在 `temp/openysm-port-1211-optional-qa/runs/gl43-trace/solo/console.log` 确认 OpenYSM 实际执行 GPU 绘制。交付 JAR 不包含该测试 agent。
- `:fabric:build` 联网构建通过。提交 `a452f44` 后执行 `./gradlew.bat --offline :fabric:clean :common:clean :fabric:build`，干净重建产物与实测 JAR 的哈希一致。回归候选 JAR SHA-256 为 `7f26ac84d0611f17ca5095581e3c2dee3491a3cf250cdc9b904b079925a91cde`。首个候选启动暴露了 1.21.1 缺少原版长矛标签的问题，现将该引用标为可选，并修复了药箭查询的类型转换和迭代错误。
- `runs/candidate02` 双客户端均进入隔离独服并完成 29 个条目的冷缓存同步。Bob 重连命中 29/29。第一人称手臂、纸娃娃、第三人称及模型界面有游戏内截图。独服分别为 Alice 设置 `Eanes.ysm` 和 `murasame.ysm`，Bob 实际看到同一名牌下的两种模型，见 `runs/candidate02/b/screenshots/qa-remote-eanes-verified.png` 和 `runs/candidate02/b/screenshots/qa-remote-murasame-verified.png`。
- `runs/candidate02solo` 用复制的世界完成真实单人启动。主机同步 29/29 个条目并退出同步状态，第三人称和纸娃娃正常显示。按 `Z` 打开动画轮盘，见 `runs/candidate02solo/solo/screenshots/qa-animation-wheel.png`。原版客户端在本机创建 OpenGL 3.2 上下文，使用 CPU 回退。
- 专服对 Alice 的内置 JK 模型分别下发 `ysm play PortQaAlice extra7`、`ysm play PortQaAlice extra1`，Bob 实机看到舞蹈和挥手，两次下发 `stop` 后均恢复待机。见 `runs/candidate02/b/screenshots/qa-playback2-jk-comparison.png`。在后续 `playfull-fixed2` 中，使用 `wine_fox/03_astronaut` 模型，通过真实鼠标在经典与现代轮盘点击 `extra0`，双端日志均记录触发。远端画面对比确认抬臂，按 W 后恢复待机。
- `runs/corpus78` 使用 78 个 `.ysm` 文件（227,382,260 字节）。独服索引第二次扫描复用 78/78 个源文件。客户端 3 GiB 堆上限下，冷缓存下载 105/105 个条目，从加入到同步结束约 54 秒。重启后命中 105/105，校验 175 ms。最终 JAR 在 `runs/corpus-final` 再次验证断点续传，断开前缓存 104 个条目，重连补齐最后一项，再次启动命中 105/105，校验 169 ms。

## 存档兼容性

- `runs/state-integrated` 使用独服实际调用 `ysm.effect_level` 的实现。玩家速度 III 返回 3、中毒 I 返回 1，合计 4。药箭的药水中毒 II 返回 2、自定义速度 IV 返回 4，合计 6。缺失或未知效果及普通箭均返回 0。正常停服并重启后，玩家的 `murasame.ysm`、`qa_texture`、两个布尔标记和 Molang 值 `3.75` 均恢复，药箭和船的模型 ID、初始化状态以及 Molang 值 `4.5`、`-2.25` 也恢复。
- 闭源 Yes Steve Model 2.6.5 Fabric（MC 1.21.1）的本地存档样本（`DataVersion=3955`）使用根级 `ysm` 下的 `model_id`、`star_models` 和 `own_models`。OpenYSM 2.6.8.1 基线与本移植都使用 `cardinal_components` 存储玩家模型相关状态。隔离实测中，旧玩家存档能登录，模型退回 `default`，旧模型选择和 Molang 数据没有自动迁移。执行保存并正常停服后，测试副本的当前 `.dat` 和 `.dat_old` 均丢弃了旧 `ysm` 根。首次加载旧世界前应另外备份存档，尤其是 `playerdata`。详见 `runs/state-integrated/server-read-legacy.log` 和 `runs/state-integrated/server-legacy-login.log`。

## 补充实机回归

- 最终候选由 `./gradlew.bat --offline :fabric:clean :common:clean :fabric:build` 干净重建，SHA-256 为 `ac218e3a0d7ad75fe96449f60a2f829469f437b76a0ea5eeb3d96ba476bfc76a`，与实体回归 JAR 一致。工程无 Gradle 单测源码，实机测试使用独立世界与客户端配置。
- 修复玩家抛射物在加入原版实体追踪前初始化、当时无广播收件人的问题。Fabric 首次或重新追踪时，向支持 OpenYSM 通道的客户端补发已初始化的抛射物和载具状态。`runs/entity-full-04` / `runs/entity-full-05` 对照实机确认药箭、三叉戟与浮标显示自定义模型，船和矿车同样显示自定义模型。`runs/entity-full-06` 的原生截图也确认普通箭、雪球显示各自的自定义模型。`runs/entity-full-07` 确认离开追踪距离再回来后，同一 UUID 的药箭恢复自定义模型。`runs/entity-full-08` 确认双肩鹦鹉及双手物品使用自定义定位点。完整实体证据索引见工作区 `temp/openysm-port-1211-qa/entity-verification.md`。1.21.1 船注册 ID 为 `minecraft:boat`。
- 文件夹或 ZIP 模型的实体几何可用注册 ID 作为 `files.vehicles` 或 `files.projectiles` 的对象键。使用任意名称加 `match` 时，上游 2.6.8.1 的二进制转换只保留名称，`match` 不随模型发送。本分支保持现有模型格式。测试用注册 ID 对象键验证正常。
- 经典动画轮盘原先仍使用三参滚轮方法，1.21.1 的四参屏幕回调没有调用它。`playfull-base2` 中滚轮停留在 1/2，按钮可到 2/2。干净构建后的 `playfull-clean` 确认经典和现代轮盘均能滚下到 2/2，滚上回 1/2，两个轮盘均能点击 `extra0` 并看到远端抬臂，按 W 恢复待机。服端命令触发和 `stop` 也通过。
- `retracking-final-25611` 用双客户端确认重生、主世界传送离开 1,024 格后返回、分批进入下界及返回主世界、两位玩家分别重连后，双方仍能看到正确的远端模型。Alice 通过界面选择 Eanes，Bob 在服端被设置为 murasame。测试期间没有重新设置模型。两端重连均命中 29/29 缓存。
- RealCamera 0.7.8-beta 修复了第三人称、关闭 RealCamera、Classic 模式和关闭 OpenYSM 绑定旋转时吞掉快捷栏滚轮的问题。`realcamera-fixed01` 实测上述四种情况滚轮回到原版快捷栏，自定义动作触发绑定后每格推进 0.10 格、限幅 ±2.50 格，暂停保留距离，停止动作归零。Mouse Absolute 模式保持玩家朝向，实测渲染横滚 −3.07° 至 +4.38°。Face Relative 随头部动作旋转，实测偏航绝对值达到 54.41°。本次触发源为 OpenYSM 动画。证据见工作区 `temp/openysm-port-1211-optional-qa/REALCAMERA-FULL-QA.md`。
- Iris 1.8.1/Sodium 0.6.1 和 Iris 1.8.8/Sodium 0.6.13 搭配 Complementary Reimagined r5.10，Mini 和 Nine-Tailed 均投下各自轮廓的阴影。关闭光影包的玩家阴影后，两种角色的阴影消失，参照柱的阴影仍在。Nine-Tailed 在午夜正常绘制。OpenGL 4.3 的真实客户端启用光影时回退到 CPU，关闭光影后同一跟踪器捕获 2,074 次 OpenYSM GPU 绘制。该光影包对 1.21.1 中不存在的部分新版群系报告可恢复警告。证据见工作区 `temp/openysm-port-1211-optional-qa/IRIS_VISUAL_RESULTS.md`。
- 最终 JAR 与 Needs of Nature 1.6.2-r1、GeckoLib 4.9.6 和 YSM-NoN Bridge 2.1.1 联动进入真实单人世界。轮盘打开时由 NoN API 触发挥手，可见范围内模型与纸娃娃姿势改变，轮盘布局保持稳定，停止并关闭轮盘后恢复待机。轮盘遮挡部分身体，本次覆盖为共存与触发验证。见工作区 `temp/bridge-1211-runtime/runs/tracking-wheel-jk`。
