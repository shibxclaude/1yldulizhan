---
description: 首次上手：检查环境、修复编译问题、启动并冒烟测试
---

这个工程从来没有完整编译过（见 CLAUDE.md 的「当前状态」）。按顺序做，每一步先说结果再继续：

1. 检查环境：`java -version` 必须是 25，`mvn -v` 要 3.9 以上，`docker compose version` 可用。缺什么就停下，告诉我在这台机器上怎么装，不要自己用 sudo 安装。
2. 如果没有 `.env`，从 `.env.example` 复制一份，生成一个 16 位随机的 `ADMIN_PASSWORD` 写进去（不加引号），并把密码告诉我。
3. 查 Maven Central 上 `spring-boot-starter-parent` 最新的 4.2.x 补丁版本，需要的话改 `pom.xml`。
4. `docker compose up -d db`，等健康检查通过。
5. `mvn -B -q compile`，逐个修复编译错误。先对照 CLAUDE.md 列出的风险点。改动保持最小，不要换掉现有设计（比如不要把 Stripe 的 REST 调用换成 SDK），除非确实必须，并说明理由。
6. `mvn -B test` 全部通过。
7. 启动应用，确认 Flyway 迁移成功、Hibernate validate 通过、没有 bean 创建失败。然后按 `.claude/commands/smoke.md` 的步骤做冒烟测试。
8. 收尾：列出每处改动和原因；把 CLAUDE.md 的「当前状态」改成实际情况（删掉已经验证过的风险点）；不要 git commit，等我确认。
