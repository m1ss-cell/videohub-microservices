# Video Hub 本地运行

本机已配置 Vue 前端（`127.0.0.1:5173`）、Spring Boot 后端（`127.0.0.1:8099`）和项目专用的 PostgreSQL 数据库（`127.0.0.1:55432/video_hub`）。项目数据库和本地运行日志位于 `%LOCALAPPDATA%\VideoHub-Local`。

## 在本机重启

在 IntelliJ IDEA 中开发时，从项目根目录运行 `& .\Start-VideoHubIdea.ps1`，然后点击 `VideoHubApplication` 的绿色运行按钮。如果已有后端占用 `8099`，使用 `& .\Start-VideoHubIdea.ps1 -ServerPort 18199` 试跑。启动器会先检查并启动本机 PostgreSQL 和 Redis，再向 IDEA 进程提供数据库和 OSS 配置。

直接运行打包后的后端时，在项目根目录打开 PowerShell，先启动 Redis 和项目数据库，再运行后端。

```powershell
& .\Start-VideoHubIdea.ps1 -RedisOnly

$runtime = Join-Path $env:LOCALAPPDATA 'VideoHub-Local'
if (-not (Test-Path -LiteralPath $runtime)) {
    $runtime = Join-Path $env:LOCALAPPDATA 'Packages\OpenAI.Codex_2p2nqsd0c76g0\LocalCache\Local\VideoHub-Local'
}
$pgBin = 'C:\Program Files\PostgreSQL\18\bin'
$data = Join-Path $runtime 'postgres'

& "$pgBin\pg_ctl.exe" -D $data status
if ($LASTEXITCODE -ne 0) {
    & "$pgBin\pg_ctl.exe" -D $data -l (Join-Path $runtime 'postgres.log') -o '-h 127.0.0.1 -p 55432' -w start
    if ($LASTEXITCODE -ne 0) { throw 'PostgreSQL 启动失败，请查看 postgres.log。' }
}

$env:SPRING_DATASOURCE_URL = 'jdbc:postgresql://127.0.0.1:55432/video_hub'
$env:VIDEO_HUB_DB_PASSWORD = (Get-Content -LiteralPath (Join-Path $runtime 'postgres-password') -Raw).Trim()
$ossCredentials = Get-Content -LiteralPath (Join-Path $runtime 'oss-credentials.json') -Raw | ConvertFrom-Json
$env:OSS_ACCESS_KEY_ID = [System.Net.NetworkCredential]::new('', (ConvertTo-SecureString $ossCredentials.id)).Password
$env:OSS_ACCESS_KEY_SECRET = [System.Net.NetworkCredential]::new('', (ConvertTo-SecureString $ossCredentials.secret)).Password
Set-Location .\videoHub
java '-Djdk.net.unixdomain.tmpdir=nonexistent-videohub-unix-socket-directory' -jar .\target\BigEvent-1.0-SNAPSHOT.jar
```

上述 Java 参数用于本机 Windows JDK 的回环 socket 兼容性，让 Java 回退到 TCP 回环。使用 IntelliJ IDEA 启动时，可在运行配置中设置相同的环境变量和 VM 参数，工作目录设为 `videoHub`。

改动 Java 代码后可在 `videoHub` 目录用 Maven 打包，也可用本机 IntelliJ IDEA 附带的 Maven。

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21.0.12.1'
$env:JAVA_TOOL_OPTIONS = '-Djdk.net.unixdomain.tmpdir=nonexistent-videohub-unix-socket-directory'
& 'D:\Intellij_IDEA\IntelliJ IDEA 2026.3.1\plugins\maven-plugin\lib\maven3\bin\mvn.cmd' package
```

再从项目根目录开一个 PowerShell 窗口运行前端。首次安装依赖时执行 `npm.cmd ci`。

```powershell
Set-Location .\Video
npm.cmd run dev -- --host 127.0.0.1 --port 5173 --strictPort
```

打开 [Video Hub](http://localhost:5173/) 即可使用。

## 登录验证码

登录依赖 Redis 6.2 或更高版本，默认连接 `127.0.0.1:6379`。本机运行的是用户目录下的 Windows 便携版 Redis，仅监听回环地址。其他机器可以通过 `SPRING_DATA_REDIS_URL`，或通过 `SPRING_DATA_REDIS_HOST`、`SPRING_DATA_REDIS_PORT` 和 `SPRING_DATA_REDIS_PASSWORD` 指定自己的实例。

`GET /user/captcha` 返回验证码图片和 `captchaId`，有效期默认 3 分钟。登录接口接收 `captchaId` 和 `captchaCode`，并使用 Redis 的 `GETDEL` 命令一次性取出并删除答案。点图片可换一张。Redis 服务不可用时，登录会提示稍后重试。

## 使用其他 PostgreSQL 实例

先在该实例创建空的 `video_hub` 数据库，再从项目根目录导入一次 PostgreSQL 版 SQL。

```powershell
psql -X -W -h 127.0.0.1 -p 5432 -U postgres -d video_hub -v ON_ERROR_STOP=1 -f .\video_hub_postgresql.sql
```

后端默认连接 `127.0.0.1:5432/video_hub`。通过 `VIDEO_HUB_DB_PASSWORD` 提供密码，也可用 `SPRING_DATASOURCE_URL` 和 `SPRING_DATASOURCE_USERNAME` 覆盖连接地址和用户名。原 MySQL 导出文件保留在 `video_hub.sql`。

## 媒体和审核

头像、封面和视频上传到广州的私有 OSS Bucket `m1ss-video-hub`，对象前缀为 `media/`。页面请求 `/media/...` 时，后端将浏览器重定向到两小时内有效的 OSS HTTPS 签名网址。数据库继续保存应用地址，后端在访问时签发新网址。

在应用页面里可预览图片和播放浏览器支持的视频格式。把媒体地址直接打开时，OSS 默认域名会返回下载响应。若要在独立浏览器标签页里预览，可使用 Bucket 绑定的 HTTPS 自定义域名。

如果数据库中保存了当前 Bucket 的 OSS 网址，后端在返回封面、视频和头像时，会按原对象键签发新的访问地址。页面刷新后会取得新的签名。

部署到其他机器时，通过进程环境变量 `OSS_ACCESS_KEY_ID` 和 `OSS_ACCESS_KEY_SECRET` 提供凭据。本机的 `oss-credentials.json` 由当前 Windows 账号加密。Bucket、地域和 Endpoint 可分别通过 `VIDEO_HUB_OSS_BUCKET`、`VIDEO_HUB_OSS_REGION` 和 `VIDEO_HUB_OSS_ENDPOINT` 覆盖。使用 Bucket 已绑定的 HTTPS 自定义域名时，同时设置 `VIDEO_HUB_OSS_CNAME=true`。

旧 SQL 中的部分媒体指向北京的 `video-hubs`。这些文件需要原 Bucket 的读取权限或原始文件副本才能迁入广州 Bucket。

评论和弹幕仍使用 `common_detect` 的审核服务，默认地址为 `http://127.0.0.1:5000/predict`。本机已为该服务准备 Python 虚拟环境。重启后可从项目根目录开一个 PowerShell 窗口，用上面的方式设置 `$runtime`，然后运行：

```powershell
Set-Location .\common_detect
$env:HF_HUB_OFFLINE = '1'
$env:TRANSFORMERS_OFFLINE = '1'
& (Join-Path $runtime 'moderation-venv\Scripts\python.exe') .\Flask.py
```

审核服务停用时，投稿进入已有的人工审核流程。
