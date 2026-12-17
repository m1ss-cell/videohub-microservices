# VideoHub 本地中间件

在当前 Windows 账号下，双击项目根目录的 [VideoHub-Middleware.cmd](../VideoHub-Middleware.cmd)。选 1 启动，选 2 查看状态，选 3 停止新增的四个组件，选 4 在本机查看 Nacos 和 Grafana 的登录信息。重启电脑后选 1 即可。也可以在项目根目录的 PowerShell 运行以下命令。

```powershell
.\VideoHub-Middleware.cmd Start
.\VideoHub-Middleware.cmd Status
.\VideoHub-Middleware.cmd Stop
```

启动时复用原项目的 PostgreSQL 和 Redis。停止时会保留这两个共享实例，原有的 `Stop-VideoHubServices.cmd` 仍独立管理它们。管理脚本只针对当前电脑已安装的实例，不设置开机自启。

## 本机入口

| 组件 | 地址 | 用途 |
| --- | --- | --- |
| PostgreSQL 18.6 | `127.0.0.1:55432/video_hub` | 复用现有数据库，旧表保留在 public |
| Redis 8.12.1 | `127.0.0.1:6379` | 复用现有进程，区分限流、会话和缓存 |
| Nacos 3.3.1 | [控制台](http://127.0.0.1:18080/) · 客户端 `127.0.0.1:8848` | 命名空间 `videohub-local`，分组 `VIDEOHUB`，客户端 gRPC 端口 9848 |
| Kafka 4.1.2 | `127.0.0.1:9092` | 单机 KRaft，控制器 9093，监控 9404 |
| Prometheus 3.17.0 | [采集状态](http://127.0.0.1:9090/targets) | 每 15 秒采集一次，保留 7 天，存储上限 1 GiB |
| Grafana OSS 13.4.0 | [本地中间件看板](http://127.0.0.1:3000/d/videohub-local/) | Nacos、Kafka、Prometheus 和 Grafana 的在线状态、分区、写入速率、内存和采集耗时 |

运行目录为 `%USERPROFILE%\.videohub\cloud`。其中 `apps` 存放软件，`config` 存放采集及 Kafka 配置，`services` 存放各模块连接参数，`logs` 存放启动日志。Nacos 使用自身目录下的嵌入式存储，Kafka、Prometheus 和 Grafana 的数据位于 `data`。控制台的随机初始密码保存在 `private\admin.txt`。请勿将本机凭据和连接文件提交到仓库。

## 各模块的连接配置

| 服务 | HTTP 端口 | PostgreSQL schema | Redis 库 | Nacos | Kafka |
| --- | ---: | --- | --- | --- | --- |
| hub-gateway | 8080 | — | 2 | 是 | — |
| hub-user | 8081 | hub_user | 3 | 是 | — |
| hub-video | 8082 | hub_video | 4 | 是 | 是 |
| hub-media-worker | 8083 | hub_media_worker | — | — | 是 |
| hub-community | 8084 | hub_community | — | 是 | 是 |
| hub-analytics | 8085 | hub_analytics | — | 是 | 是 |
| hub-business | 8086 | hub_business | — | 是 | 是 |

六个数据库账号分别拥有各自的空 schema。Flyway 指向本模块的 schema。未迁移旧表或复制业务数据。Redis 的逻辑库用于分开键名，仍然共享内存和实例故障范围。

[父 POM](../pom.xml) 已为 `spring-boot:run` 配置按模块加载外部属性。将来补齐启动类后，若直接用 IDEA 运行 Java 主类，在对应运行配置的环境变量中指定以下值。这里以用户服务为例，其他服务只需换文件名。

```text
SPRING_CONFIG_ADDITIONAL_LOCATION=optional:file:C:/Users/xie youtao/.videohub/cloud/services/hub-user.properties
```

视频服务和转码进程沿用原有 OSS 桶地址，继续通过 `OSS_ACCESS_KEY_ID` 和 `OSS_ACCESS_KEY_SECRET` 读取凭据。未复制云密钥，也未访问远程桶。转码配置引用本机现有 FFmpeg 和 ffprobe。七个服务尚无启动类，因此不会在 Nacos 中看到七个在线实例。Prometheus 的 `config\services.json` 目前是空列表，等各服务真正提供可访问的监控端点后再加入采集。

## Kafka 主题和本地限制

根据七服务架构文档创建以下主题，每个主题 3 个分区、1 个副本。单机环境没有副本容灾，保留期为 72 小时，每分区保留上限 256 MiB。

- 转码任务使用 `TranscodeRequested.v1`、`TranscodeStarted.v1`、`TranscodeCompleted.v1`、`TranscodeFailed.v1`。
- 清理与下架使用 `MediaCleanupRequested.v1`、`VideoDeleted.v1`。
- 统计与合作使用 `VideoStatsUpdated.v1`、`CooperationChanged.v1`。

Windows 在测试删除主题时拒绝重命名被占用的分区目录，导致单节点退出。本机已设置 `delete.topic.enable=false` 和 `auto.create.topics.enable=false`。消息按保留策略过期，新增主题需显式创建。所有组件仅监听本机回环地址，本地明文 Kafka 配置适用于单机开发。
