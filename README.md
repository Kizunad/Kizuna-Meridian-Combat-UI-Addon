# Kizuna 经脉战斗 UI

Minecraft 26.2 Fabric 附属：`R` 切换战斗架势，架势内 1–0 施放客户端十槽中的已学功法。
v1.1 支持第一人称与独立越肩镜头，架势内默认用 `V` 切换并记忆选择。
架势内显示十槽图标、冷却和不可用状态，缺图时显示文字。

使用、构建、协议、接口需求及验证记录统一维护在 [Wiki](docs/wiki/Home.md)。
本地文件清单和验收结果见 [v1.1 交付记录](docs/wiki/Delivery-v1.1.md) 与 [首版记录](docs/wiki/Delivery.md)。
当前图标栏的依赖、改动与测试见 [图标栏交付](docs/wiki/Delivery-HUD.md)。

原创部分采用 [PolyForm Noncommercial 1.0.0](LICENSE)，第三方依赖见 [许可说明](THIRD_PARTY_NOTICES.md)。

## 构建与测试

不需要维护者用的 kz 脚本。装好 JDK 25，把 [Kizuna-Meridian-Mod-Framework](https://github.com/Kizunad/Kizuna-Meridian-Mod-Framework) 和本仓克隆到同一个目录，在本仓目录运行：

```sh
python3 ../Kizuna-Meridian-Mod-Framework/scripts/siblings.py
./gradlew test
```

`siblings.py` 克隆缺的兄弟仓，并编好编译时要读的别的仓 JAR。GameTest、客户端验收和提 PR 的约定见[参与开发](https://github.com/Kizunad/Kizuna-Meridian-Mod-Framework/blob/main/CONTRIBUTING.md)。
