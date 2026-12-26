# HNMTN-Q Jailbreak

**HONOR X70（HNMTN-Q / Android 16 / 6.1.157）专用 APK**：在 Android 手机内完成 CVE-2026-98260 的 `posix_cpu_timer` UAF，零写 `sig_enforce`，伪造 full-cap `cred`，再通过 `ksud late-load` 把控制权交给 KernelSU 管理器（越狱模式）。

前置权限通过 **Shizuku** 获取；Shizuku 的启动使用 Android 11+ 的 **无线调试配对** 流程，不需要电脑。

[![build](https://github.com/GetLogBy/HNMTN-Q-Jailbreak/actions/workflows/build.yml/badge.svg)](https://github.com/GetLogBy/HNMTN-Q-Jailbreak/actions/workflows/build.yml)

> 仅用于用户自有或获授权的设备。会触发内核 UAF，可能 panic/重启；不刷写分区、不解锁 Bootloader、不修改持久系统、不删除用户数据。只在 `HNMTN-Q` + `6.1.157-android14-11-g19a495a97bff` 上放行。

## 直接下载

打开 [Actions](https://github.com/GetLogBy/HNMTN-Q-Jailbreak/actions/workflows/build.yml)，进入最新一次成功的 `build`，在页面底部下载 `hnmtn-q-jailbreak-apk` artifact，解压后得到：

- `app-release.apk`（推荐，debug 签名，可直接安装）
- `app-debug.apk`

推送 `v*` tag 时，release APK 也会自动附加到 GitHub Release。

## 前置条件

- HONOR X70 / `HNMTN-Q`，Android 16（SDK 36），构建 `10.0.0.175(C00E157R103P1)`
- 内核 `6.1.157-android14-11-g19a495a97bff`
- 已安装 **Shizuku**（`moe.shizuku.privileged.api`）
- 已安装 **KernelSU 管理器**（`me.weishu.kernelsu`，v3.3.2 实测）
- 手机已连接 Wi-Fi（用于 Android 无线调试配对）

## 用 Android 无线调试启动 Shizuku

本应用不保存配对码，也不自行实现 ADB 配对；配对使用 Shizuku 官方的“通过无线调试启动”流程：

1. 安装并打开 Shizuku。
2. 在系统设置中开启 **开发者选项 → 无线调试**（需 Wi-Fi）。
3. 在 Shizuku 中选择 **通过无线调试启动**，按提示输入 Android 无线调试页面里的 **配对码**。
4. 配对成功后 Shizuku 会以 shell（uid 2000）身份运行。
5. 回到本应用，点 **授权 Shizuku**，在弹窗中允许。

应用里的“打开 Shizuku”“开发者选项”按钮就是为这个流程准备的；如果 Shizuku 已通过 ADB/root 启动，也可以直接授权。

## 使用

1. 安装 APK，打开应用。
2. 确认状态卡显示：
   - 设备：`HNMTN-Q · Android 36 · 6.1.157-android14-11-g19a495a97bff`
   - Shizuku：已连接（uid=2000）
   - KernelSU 管理器：已安装
3. 点 **开始越狱（KernelSU 越狱模式）**，阅读确认框后开始。
4. 应用会：
   - 校验内置 `timer_honor_x70` 的 SHA-256；
   - 推到 `/data/local/tmp/hnmtn-98260/timer_honor_x70`；
   - 从 KernelSU 管理器 APK 的 `lib/arm64-v8a/libksud.so` 提取 `ksud`；
   - 以 detached 方式启动 `./timer_honor_x70 fake`；
   - 轮询日志，直到 `KSU_LOADED`、park 或退出。
5. 成功后应用会打开 KernelSU 管理器；管理器应显示 **“工作中 [越狱模式]”**。

如果当前已经加载了 `kernelsu` 模块，应用会跳过 UAF，不会重复触发。

## 它在设备上做什么

```text
Shizuku UserService (uid 2000, u:r:shell:s0)
  └─ /data/local/tmp/hnmtn-98260/timer_honor_x70 fake
       ├─ posix_cpu_timer UAF → 8 字节零写原语
       ├─ 清零 selinux_state.enforcing（临时）
       ├─ 伪造 full-cap cred
       ├─ 清零 sig_enforce（CONFIG_MODULE_SIG_FORCE=y）
       └─ worker 进入 init 域
            └─ bind-mount ksud 到 /system/bin/logcat
                 └─ ksud late-load --kmi android14-6.1 \
                      --package-name me.weishu.kernelsu
```

关键点：

- 本机 `CONFIG_MODULE_SIG_FORCE=y`，直接 `echo 0 > /sys/module/module/parameters/sig_enforce` 会被 `bool_enable_only` 拒绝，所以 exploit 在唤醒 worker 前用 UAF 把 `sig_enforce` 置 0。
- `ksud` 由 KernelSU 管理器 APK 自带，应用不内置管理器，也不修改管理器 APK。
- 不传 `--allow-shell`；su 授权由 KernelSU 管理器负责。
- late-load 会写 `/data/adb` 下的 KernelSU 数据；不刷 boot、不解 BL。
- 重启后 LKM 消失，`sig_enforce` 恢复；再次使用需重新运行。
- 同一次开机只应成功运行一次；`boot_id` 守卫会拒绝重复触发。

## 失败与恢复

- **内核 panic/重启**：设备会自动重启；重启后 `getenforce` 应为 `Enforcing`，`id` 为 uid 2000，`which su` 为空。
- **进程 park**：日志会出现 `parking without reap` 或 `PARKED_AFTER_SUCCESS`。**不要 kill 进程**；清理只能重启设备。应用会禁用再次运行。
- **KSU_MISSING**：查看应用日志；常见原因是 `ksud` 与管理器不匹配、late-load 失败或模块签名仍被强制。
- **SELinux 不是 Enforcing**：检查日志中的 `[ksu] late-load` 与管理器状态；必要时重启恢复。

## 构建

### 本地

需要 JDK 17、Android SDK 35、Gradle 8.9（仓库自带 wrapper）：

```sh
export ANDROID_HOME=/path/to/android-sdk
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
```

产物在 `app/build/outputs/apk/`。

### GitHub Actions

推送到 `main`、开 PR、手动 `workflow_dispatch` 或推 `v*` tag 都会触发 [`.github/workflows/build.yml`](.github/workflows/build.yml)：

1. 校验内置 payload 的 SHA-256；
2. 跑单元测试；
3. 构建 debug/release APK；
4. 上传 `hnmtn-q-jailbreak-apk` artifact；
5. tag 构建额外发布 GitHub Release。

## 重新编译 payload

`app/src/main/assets/payload/timer_honor_x70` 是预编译的静态 aarch64 二进制，源码在 [`exploit/timer_honor_x70.c`](exploit/timer_honor_x70.c)。如需重新编译：

```sh
ZIG=/path/to/zig scripts/build_98260.sh
```

重新编译后需要同步更新：

- `app/src/main/assets/payload/timer_honor_x70`
- `app/build.gradle.kts` 里的 `PAYLOAD_SHA256`
- `.github/workflows/build.yml` 里的校验值

## 目录

```text
app/                     Compose UI + Shizuku UserService + exploit 编排
app/src/main/assets/     内置静态 aarch64 exploit
exploit/                 C 源码与上游 MIT 许可
scripts/build_98260.sh   payload 编译脚本（zig cc / musl static）
.github/workflows/       GitHub Actions 构建与 tag release
```

## 能力边界

- 只支持 `HNMTN-Q` / `6.1.157-android14-11-g19a495a97bff` / Android 16。
- 只支持 `me.weishu.kernelsu` 管理器；其他 KernelSU 分支需要重新适配包名和 `ksud`。
- 依赖 tracefs 可写；Shizuku 必须以 shell（uid 2000）或 root 运行。
- 不提供持久 root；重启后失效。
- 不自动安装 Shizuku / KernelSU 管理器，也不代替用户完成 Android 配对码输入。
- 应用内没有 `--allow-shell`，也不直接修改 `/data/adb` 之外的持久分区。

## 许可与致谢

- 本仓库应用代码：MIT，见 [`LICENSE`](LICENSE)。
- `exploit/timer_honor_x70.c` 基于 [`ANYAEGW/CVE-2026-98260-amg-an00`](https://github.com/ANYAEGW/CVE-2026-98260-amg-an00)（MIT），许可见 [`exploit/LICENSE.ANYAEGW`](exploit/LICENSE.ANYAEGW)。
- 上游还包括 [`woshigenm/CVE-2026-98260`](https://github.com/woshigenm/CVE-2026-98260)、[`yoro1836/SamTimer`](https://github.com/yoro1836/SamTimer) 等 MIT 项目。
- Shizuku：提供 shell 上下文；KernelSU：提供 late-load 与越狱模式。
