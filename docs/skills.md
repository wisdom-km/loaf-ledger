# Skills

This page lists the skills actually used while building 留期 (loaf-ledger). There are five. All five are from the owner's skill library, [wisdom-km/agent-skills](https://github.com/wisdom-km/agent-skills). They were applied in order: decide the architecture, write the agent docs, turn the rules into checks, then ship one slice at a time. When a failure had no known cause, the log skill was used. Other skills installed on the machine are not counted here. The evidence table is `SKILL_MAP.md`. The technical route is in [the Vibe Coding note](vibe-coding.md). The rest of this file is Chinese.

回到 [中文首页](../README.md) 或 [English](../README.en.md)。技术路线在 [技术路线](vibe-coding.md)。下面这五条和 `SKILL_MAP.md` 一致，都在总库 [agent-skills](https://github.com/wisdom-km/agent-skills)。机器上还装了别人的技能，留期没有把那些记成用过。技能正文里引用过别人的文章和思路，那些链接留在总库的技能文件里，不在这里再开一份。

## 总库

[wisdom-km/agent-skills](https://github.com/wisdom-km/agent-skills)

| 技能 | 在总库里的位置 |
| --- | --- |
| architecture-from-idea | [skills/architecture-from-idea](https://github.com/wisdom-km/agent-skills/tree/main/skills/architecture-from-idea) |
| agent-constraint-docs | [skills/agent-constraint-docs](https://github.com/wisdom-km/agent-skills/tree/main/skills/agent-constraint-docs) |
| architecture-guardrails | [skills/architecture-guardrails](https://github.com/wisdom-km/agent-skills/tree/main/skills/architecture-guardrails) |
| vibe-coding-loop | [skills/vibe-coding-loop](https://github.com/wisdom-km/agent-skills/tree/main/skills/vibe-coding-loop) |
| debug-with-logs | [skills/debug-with-logs](https://github.com/wisdom-km/agent-skills/tree/main/skills/debug-with-logs) |

## 顺序

1. `architecture-from-idea`：架构还没定时，先选档位。
2. `agent-constraint-docs`：档位定了之后，写成代理会读的文档。
3. `architecture-guardrails`：写成文档的规则，交给测试和 GitHub 规则集去拦。
4. `vibe-coding-loop`：每一版走一刀。先写清目标，再在分层里改，然后跑命令。
5. `debug-with-logs`：只有原因还不知道的失败才走这一条。先拿 `request_id` 对日志。

## [architecture-from-idea](https://github.com/wisdom-km/agent-skills/tree/main/skills/architecture-from-idea)

状态：用过。

架构还没定。可选的是用完即扔的原型、只打通一条路径的曳光弹，或者按长期项目写依赖方向、但范围保持小。2026-12-14 的选择是「长期小项目」，写在 `docs/adr/0001-long-term-small.md`。规格从这一步就定成一台手机、按批次入库。SQLite 里会是真实进货数据。

## [agent-constraint-docs](https://github.com/wisdom-km/agent-skills/tree/main/skills/agent-constraint-docs)

状态：用过。

档位写下来之后，约束落成四份代理文档：

- `AGENTS.md`：开工指针和命令表
- `PRD.md`：产品句子
- `ARCHITECTURE.md`：依赖方向、端口、数据、日志表
- `RULES.md`：协作禁令

冲突时的顺序写在 `AGENTS.md`：用户当场的明确指示，然后 `RULES.md`，然后 `ARCHITECTURE.md`，然后 `PRD.md`。

## [architecture-guardrails](https://github.com/wisdom-km/agent-skills/tree/main/skills/architecture-guardrails)

状态：用过一部分。

依赖方向和 400 行上限由 `core` 里的 `ArchitectureTest` 检查。`:core:test` 会跑它。`ui` 不能打开数据库，也不能发网络请求。不能建 `utils` 或 `helpers`。

`main` 不能直接推。规则集 29479407 要求先开 pull request，并且状态检查 `core` 要通过。密钥扫描和推送保护开着。

400 行守卫已经接上。2026-12-15 的在架手测已经记过。多日后台锁屏响铃压测和完整跨机恢复仍待专项核实。

## [vibe-coding-loop](https://github.com/wisdom-km/agent-skills/tree/main/skills/vibe-coding-loop)

状态：用过。

每一版是一个切片。0.2.45 这一刀是小期的回答排版、卡片折叠，以及本机历史对话。对话在 `files/chats/sessions.json`，不进账本数据库。只是提问不再重排闹钟。

2026-12-16 在本机跑过：

- `:core:test --rerun-tasks`，退出码 0，27 组，109 项
- `:app:assembleDebug`，退出码 0
- 调试包 14,701,256 字节，versionCode 47

同一天店主拍下了在架、分类抽屉、小期改名、月历和测试闹钟。卡片折叠和历史抽屉没有出现在这几张图里。多日后台锁屏响铃压测、完整跨机恢复和火山引擎实呼仍待专项核实。

分层和这一刀怎么走，写在 [技术路线](vibe-coding.md)。

## [debug-with-logs](https://github.com/wisdom-km/agent-skills/tree/main/skills/debug-with-logs)

状态：用过。

2026-12-15 15:13:15 打开之后没有 `name_renamed`。15:14:46 又出现 `pull_notice`，进程重新起来了。当时 `setName` 去改 `batch.name`，品名实际在 `product` 表。成功看 `name_renamed`。失败看 `name_rename_failed` 的 `cause`，只记异常类名。

## 证据表

五行的状态、证据和下一步都在仓库根目录的 [`SKILL_MAP.md`](../SKILL_MAP.md)。这篇是说明。那张表是对照。两处说法不一致时，以表里的证据为准，再回来改这篇。
