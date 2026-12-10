# 仓库协作约定

- 沟通、文档和意图注释使用简体中文；公开标识符使用英文。
- 遵守 `~/.codex/AGENTS.md` 的 Java 代码形状规则，每个方法与构造器写中文意图注释。
- `shared/` 只放 Protobuf；`core/` 是 Java 25 纯 Java；`fabric/` 适配 Minecraft 26.2，用 Mojang 官方名，Loom 1.19.3 不重映射，开发运行与安装共用 `build/libs` 的发布 JAR。
- 硬依赖功法框架公开接口与 Framework 的 `/meridian` 注册点，不依赖 Human、Inventory UI 或具体功法内容。
- 槽位只保存在客户端；服务端逐次调用 TechniqueService 校验，不持有槽位。
- 范围为架势、十槽、槽位指令（服务端节点下发、客户端本地保存）、动作栏和第一人称/越肩两模式，包含十槽图标 HUD；不做动画。连招和自动攻击由两个附属做（Kizuna-Meridian-Combo-Addon、Kizuna-Meridian-Auto-Attack-Addon），本仓只给它们留公开口子，见 docs/wiki/Contracts.md「附属口子」。
- 镜头、移动换算与模式会话逻辑放 core；客户端 Mixin 只连接原版输入、实体和渲染。
- 网络线程只接纳限流后的有界字节，服务端线程解码并处理。
- 文档唯一编辑源为 `docs/wiki/`，README 仅作入口。
- 交付执行文档检查与 `git diff --check`。
- 不修改依赖仓库；提交、推送和远端建仓分别按用户授权执行。
- 原创部分采用 PolyForm Noncommercial 1.0.0，保留第三方许可。

## 构建和测试

构建、测试一律走工作区的 `kz`（`~/Code/Kizuna-remote-session/scripts/kz`），不直接运行 `./gradlew`。细则以 `~/Code/Kizuna-remote-session/handoff/codex-worker-rules.md` 为准，动手前先读。

- 单测、构建和服务端 GameTest：`kz test ~/Code/<本仓的 worktree>`
- 要带上别的仓的 worktree 一起测：每个加一次 `--with ~/Code/<那个仓的 worktree>`
- 客户端测试：`kz client ~/Code/<本仓的 worktree>` 列出有哪些项，`kz client ~/Code/<本仓的 worktree> <项>` 跑其中一项
- 要自己写 Gradle 参数时：`kz gradle ~/Code/<本仓的 worktree> -- <参数>`
- 不提交、不推送；在自己的 worktree（`~/Code/wt-*`）里改，不改主目录。
