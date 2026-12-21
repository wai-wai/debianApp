# Debian-in-App 能力边界调研：这套壳子里到底能跑什么

> 前提：PRoot 用户态 Debian + Android 原生 UI（不 root、无独立内核、无容器运行时）
> 机型基准：iQOO Neo9（骁龙 8 Gen 2，arm64，Android 16）

---

## 0. 先说判断口径

这份清单分三档，不要混着看：

- **A 档：装完就能跑**，只要 CPU 和内存够。
- **B 档：能跑但要改造**，需要降级配置、换实现或加参数。
- **C 档：跑不了**，受 Android 内核与权限限制，改代码也没用。

还有一个容易误判的点：**PRoot 只拦截系统调用，不拖慢纯计算**。所以"矩阵乘法、模型推理"这类 syscall 少的负载，几乎等于原生速度；而"编译、apt 安装、pip 构建"这类 fork + 文件系统密集的负载，会慢 1.5–3 倍。

---

## 1. A 档：装完就能跑

| 类别 | 具体 | 备注 |
| --- | --- | --- |
| 解释器 | Python 3、Node.js、PHP、Ruby、Perl | 纯 Python 包、大部分 npm 包直接可用 |
| 编译工具链 | gcc/g++/clang、make、cmake、rustc/cargo、go | 能用，编译大项目慢 |
| 版本控制 | git（含 SSH）、gh | 凭据要自己注入 |
| 文本/文档 | vim、neovim、pandoc、jq、grep/sed/awk、rg | 无坑 |
| 媒体 | ffmpeg（软编软解）、ImageMagick、exiftool、sox | 见 B 档性能说明 |
| 网络工具 | curl、wget、aria2、yt-dlp、rclone、nmap（部分扫描受限） | 共享手机网络栈 |
| 数据库 | SQLite | 最稳，推荐做本地数据层 |
| 服务端 | nginx、caddy、Flask/FastAPI、Express | 监听 127.0.0.1，UI 用 WebView 或直接 RPC |
| 缓存 | Redis | 单进程 + fork 正常 |
| 终端/会话 | tmux、byobu | 长任务必备 |
| 包管理 | apt（Debian 源） | 慢但可用 |

这一档就是"能当一台低配 Linux 服务器用"的部分，也是绝大多数工具类 App 的真实需求。

---

## 2. B 档：能跑但要改造

| 项目 | 现状 | 需要的改造 |
| --- | --- | --- |
| numpy / pandas / scipy | aarch64 官方 wheel 直接装（glibc 环境，不是 Termux 的 Bionic） | 无；注意内存，pandas 大表容易触发 LMK |
| PyTorch（CPU） | 有 `manylinux_2_28_aarch64` 官方 wheel，CPU 版可用 | 不要装 CUDA/ROCm 变体；模型控制在小尺寸 |
| ONNX Runtime / TFLite | aarch64 wheel 有 | 只能 CPU EP；别指望 GPU/NNAPI |
| OpenCV | wheel 有时缺 aarch64 | 优先 `pip`，失败则 `apt install python3-opencv` |
| PostgreSQL | **可以在 proot 里跑**，社区已有 Immich 全栈移植案例 | 必须建独立 `postgres` 用户，不能以 root 启动；`shared_buffers` 调小 |
| MariaDB/MySQL | 能起，但 AIO 相关 syscall 受限 | 关 `io_uring`/native AIO，降并发 |
| Node 原生模块 | sharp、bcrypt 等需要重编 | 设 `npm_config_platform=linux`、`npm_config_libc=glibc`，或直接源码编译 |
| Jupyter | 能跑 | 用 WebView 打开 `127.0.0.1:8888`，别指望浏览器外链 |
| Linux 图形界面 | Xvfb + VNC 能跑 | 体验差、耗电高，只适合偶尔用；不要把 UI 建在这上面 |
| 服务编排 | 无 systemd | 用 s6/runit/supervisord 起多进程，或在 App 侧托管 |
| 常驻多进程 | 受 32 子进程上限约束 | 引导用户关"限制子进程"，或合并进程数 |

---

## 3. C 档：跑不了（别在这上面浪费时间）

| 需求 | 原因 |
| --- | --- |
| Docker / Podman / k8s | 没有 namespace、cgroup、seccomp 控制，proot 只是路径重写 |
| systemd / OpenRC 全套 | 需要 PID 1 和内核事件源，proot 里不可行 |
| 内核模块、eBPF、iptables | 无 root、无 CAP_NET_ADMIN |
| mount / FUSE / 挂载网络盘 | 没有挂载权限；Android 也没有 FUSE 给普通应用 |
| GPU 计算（Vulkan/OpenCL/CUDA） | App 打不开 `/dev/kgsl-3d0`，Linux 二进制拿不到 Adreno 驱动 |
| NPU / QNN / NNAPI | 只对 Android 原生进程开放 |
| MediaCodec 硬编硬解 | 同上，proot 里只能用 ffmpeg 软编 |
| 摄像头/麦克风/传感器/GPS | 需要经 App 层桥接，Linux 侧看不到设备节点 |
| USB / 串口 / ADB 本地设备 | 无 USB 权限；只能连网络 adb |
| Wine / 安卓模拟器 / QEMU 全系统 | 缺 syscall 支持或性能不可接受 |
| 真正的 root 权限 | proot 的 `-0` 只是伪造 uid，改内核/硬件状态无效 |

---

## 4. 性能现实（8 Gen 2 量级）

| 场景 | 预期 | 说明 |
| --- | --- | --- |
| `python3 -c pass` | 200–400 ms | 冷启动，proot 有固定开销 |
| numpy 1000×1000 矩阵乘 | 与原生接近 | 纯计算，syscall 少 |
| pip 安装带编译的包 | 比原生慢 2–3× | fork + 文件系统密集 |
| apt 装 20 个包 | 1–3 分钟 | 视网络与包大小 |
| 编译中等 C 项目 | 慢 1.5–2× | 小文件多时更明显 |
| LLM 1B（Q4，llama.cpp，CPU） | 25–35 tok/s | 与原生接近，proot 影响可忽略 |
| LLM 3B（Q4） | 12–18 tok/s | 可用，能当离线助手 |
| LLM 7B（Q4） | 3–16 tok/s | 差异极大，取决于线程绑核与量化；不要承诺 |
| whisper 小模型转写 | 接近实时 | CPU 推理，发热明显 |
| ffmpeg 1080p→720p 软编 | 明显慢于实时以上 | 长视频会烫手，建议限制时长 |

结论：**计算型任务可用，IO/fork 型任务要有耐心，GPU/NPU 型任务不要做。**

---

## 5. 这套架构最适合的 5 个产品形态

1. **本地 Python 自动化控制台**：脚本仓库 + 参数表单 + 结果面板。UI 全原生，Debian 只跑脚本，最契合。
2. **离线媒体/文档处理工具**：批量转码、PDF 处理、OCR、图片压缩。一次任务、一个进度条，天然适合 RPC。
3. **本地 AI 工具箱**：llama.cpp / whisper.cpp / TTS，全程 CPU。用 1B–3B 模型，UI 做对话与设置，别做长上下文。
4. **自托管服务控制台**：Postgres + Redis + Node 在本地起，App 做管理面板（Immich 类已有人跑通）。
5. **教学/练习沙箱**：给学习者一个真 Linux，UI 出题、校验输出、看终端流。

反过来，这几类别做：需要 GPU 的推理与实时视频、重度依赖相机/传感器的应用、需要 root 的系统工具、要求秒级冷启动的轻工具（直接用原生实现更快）。

---

## 6. 建议的实测验收（半天可跑完）

按这个顺序在真机上打表，得到你自己的数字，再决定做哪个形态：

```bash
# 1. 基础开销
time python3 -c "pass"
# 2. 纯计算
python3 -c "import numpy as np; a=np.random.rand(1000,1000); b=a@a; print(b[0,0])"
# 3. 包管理
time pip install requests
time apt-get install -y --no-install-recommends ripgrep
# 4. 编译
time sh -c 'echo "int main(){return 0;}" > t.c && gcc t.c -o t'
# 5. 媒体
time ffmpeg -i in.mp4 -vf scale=1280:720 -c:v libx264 -preset veryfast out.mp4
# 6. LLM（放 1B GGUF 到 /root）
time ./llama-cli -m qwen2.5-1.5b-q4_k_m.gguf -p "用一句话介绍郑州" -n 64 -t 4
```

同时记录：峰值内存（`free -m` / Android 内存面板）、机身温度、耗电百分比，以及任务期间 App 是否被系统杀。

---

## 7. 参考来源

- PRoot / proot-distro 限制（ptrace 开销、无内核模块、无真 root、无 systemd、无 namespace）：https://pypi.org/project/proot-distro/5.1.5/
- Termux 与 Linux 的差异（Bionic、无 FHS、单用户）：https://wiki.termux.com/wiki/Differences_from_Linux
- Termux PRoot 说明（`-0` 伪 root、bind `/dev /proc /sys`）：https://wiki.termux.com/wiki/PRoot
- proot 下 apt 权限错误的 seccomp 处理：https://neos35.tistory.com/561
- Android 上跑 Postgres + Redis + Node 全栈的实录：https://tools.30tools.com/blogs/gennyi07/immich-on-androidtermux-without-docker-root-or-glibc-aarch64-port-301i
- 手机 CPU 跑 llama.cpp 的分档数据：https://www.ertas.ai/blog/llm-android-benchmarks-snapdragon-tensor
- 8 Gen 2 上 7B Q4 的调优实测：https://xckevin.com/en/blog/android-gguf-llama-cpp-on-device-inference/
- PyTorch aarch64 CPU wheel：https://download.pytorch.org/whl/nightly/torch/