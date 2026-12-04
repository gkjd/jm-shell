# JM 本地 · 壳 APK

把手机上的 `jm-web`（本地漫画浏览器，`http://127.0.0.1:8080`）包成一个可点的 App 图标。

**它只是外壳**：不抓数据、不存漫画。接口与封面都由本机 jm-web 服务提供，
所以用之前先把服务起起来：

```bash
sh /sdcard/dsh/jm-web/start.sh
```

服务没起来时，App 会显示提示页并每 3 秒自动重试 5 次。

## 结构

| 文件 | 作用 |
|---|---|
| `app/src/main/java/app/jmweb/MainActivity.java` | 全屏 WebView + 断线提示页 + 返回键处理 |
| `app/src/main/AndroidManifest.xml` | 仅 INTERNET 权限，回环明文放行 |
| `.github/workflows/build.yml` | CI：JDK 17 + Android SDK + Gradle 8.7，release 签名打包 |

## 构建

推送到 `master` 自动构建，产物在 Actions 的 `jm-shell-apk`。
本地构建需要 Android SDK：

```bash
gradle assembleRelease
```

签名用 CI 临时生成的 `keystore.jks`（CN=DSH Build），**不是**官方签名，
装之前若已有同包名应用需先卸载。
