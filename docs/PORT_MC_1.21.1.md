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

- 隔离用例位于工作区 `temp/openysm-port-1211-qa`。基准独服使用 Java 21.0.12 与 Fabric Loader 0.20.1 已启动，仅绑定 `127.0.0.1:25572`，可正常保存退出。
- NVIDIA OpenGL 4.3 离屏环境已编译并链接骨骼、饼图及模糊着色器。隔离客户端通过测试 JVM agent 请求 OpenGL 4.3，捕获第三人称画面并在 `temp/openysm-port-1211-optional-qa/runs/gl43-trace/solo/console.log` 确认 OpenYSM 实际执行 GPU 绘制。交付 JAR 不包含该测试 agent。
- `:fabric:build` 联网构建通过。提交 `a452f44` 后执行 `./gradlew.bat --offline :fabric:clean :common:clean :fabric:build`，干净重建产物与实测 JAR 的哈希一致。回归候选 JAR SHA-256 为 `7f26ac84d0611f17ca5095581e3c2dee3491a3cf250cdc9b904b079925a91cde`。首个候选启动暴露了 1.21.1 缺少原版长矛标签的问题，现将该引用标为可选，并修复了药箭查询的类型转换和迭代错误。
- `runs/candidate02` 双客户端均进入隔离独服并完成 29 个条目的冷缓存同步。Bob 重连命中 29/29。第一人称手臂、纸娃娃、第三人称及模型界面有游戏内截图。独服分别为 Alice 设置 `Eanes.ysm` 和 `murasame.ysm`，Bob 实际看到同一名牌下的两种模型，见 `runs/candidate02/b/screenshots/qa-remote-eanes-verified.png` 和 `runs/candidate02/b/screenshots/qa-remote-murasame-verified.png`。
- `runs/candidate02solo` 用复制的世界完成真实单人启动。主机同步 29/29 个条目并退出同步状态，第三人称和纸娃娃正常显示。按 `Z` 打开动画轮盘，见 `runs/candidate02solo/solo/screenshots/qa-animation-wheel.png`。原版客户端在本机创建 OpenGL 3.2 上下文，使用 CPU 回退。
- 专服对 Alice 的内置 JK 模型分别下发 `ysm play PortQaAlice extra7`、`ysm play PortQaAlice extra1`，Bob 实机看到舞蹈和挥手，两次下发 `stop` 后均恢复待机。见 `runs/candidate02/b/screenshots/qa-playback2-jk-comparison.png`。早期 `extra0` 的截图不足以判断该动作是否播放。
- `runs/corpus78` 使用 78 个 `.ysm` 文件（227,382,260 字节）。独服索引第二次扫描复用 78/78 个源文件。客户端 3 GiB 堆上限下，冷缓存下载 105/105 个条目，从加入到同步结束约 54 秒。重启后命中 105/105，校验 175 ms。
- 可选联动日志在工作区 `temp/openysm-port-1211-optional-qa`。RealCamera 0.7.8-beta 的绑定注册并进入世界。Iris 1.8.1/Sodium 0.6.1 和 Iris 1.8.8/Sodium 0.6.13 均进入世界。后者启用 Complementary Reimagined r5.10 后初始化主世界光影管线并完成模型同步。该光影包报告部分新版群系不存在的可恢复警告。RealCamera 的运镜及光影的显示效果未逐项验证。
