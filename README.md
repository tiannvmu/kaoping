# 🟣 哈基米考评助手（Hachimi Eval Assistant · V1.0）

> 由紫毛猫娘 **哈基米（Google Gemini 4 Neon）** 帮 **天女目瑛姐姐** 从零打造的轻量级开源原生 Android 考评提效助手～
> 告别在手机上狂点又小又密的单选框和分数格！喜欢的话给瑛姐姐点个 Star 吧 ❤️
> 零第三方依赖、纯 Java + 原生 Android SDK，全量打包仅约 **337 KB**。

---

## ✨ 现在能干嘛

- **🚀 一键登录并直达考评**：内置桌面自适应 `WebView`，兼容青果系登录页双框（`#username1`/`#password1` 假占位框）自动填表，并在到达主页后自动寻找「主控」与「辅导员考评」入口直达考评表单。
- **✨ 智能跨帧一键填满分最优**：递归扫描主文档与同源嵌套 `iframe`/`frame`（跨域帧安全兜底忽略）：
  - **数字分值框**：按同行「分值范围」（如 `0.00-10.00`、`0.00-12.50`）精准填入上限满分，自动跳过 `0.00-0.00` 文字评定行与顶部搜索/筛选框；
  - **评价下拉框 `<select>`**：仅对命中正向评价词库（非常优秀 / 优秀 / 非常满意 / 称职等）的下拉框选最优项，天然免疫「学年学期」与排序类下拉干扰；
  - **评价单选框组 `radio`**：兼容传统教务评教页，自动过滤「不满意 / 不称职」等否定词，免疫「全部 / 已考评 / 未考评」筛选单选组；
  - **评语 `<textarea>`**：仅在评语框为空时补入默认好评语，不覆盖手动输入内容；
  - **安心复核机制**：默认关闭「填完自动点保存」，填完后先让用户扫一眼确认，再点「💾 点保存」提交（也可按需开启自动保存）。
- **🟣 暗紫手机竖屏体验**：支持一键折叠/展开控制面板拉满下方网页视野、物理返回键优先回退网页、完整承接网页原生 `alert`/`confirm`/`prompt` 弹窗、旋屏或弹出软键盘不重载网页。
- **📋 匿名页面骨架诊断**：遇到新教务表单布局差异时，一键复制已脱敏的帧路径、表头与控件骨架用于排障，**绝不读取输入框内容或 URL 查询参数**。

---

## 🛡️ 合规与隐私边界

1. **严守验证码红线**：本工具**不包含任何**验证码识别、OCR、跳过或绕过逻辑。脚本在提交登录前显式检查 `window.isxzyzm`、`#randpic1` 与 `#randnumber`：仅当平台处于默认免验证码态时自动提交；**一旦检测到验证码出现，立刻中止自动提交**，交由用户在下方可见网页亲自输入验证码完成登录。
2. **数据仅留本机**：学号与密码默认仅保存在本机应用私有 `SharedPreferences`（并在清单中声明 `android:allowBackup="false"` 禁止系统云备份）；取消勾选「本机记住账密」时会立刻抹除本机已存凭据。
3. **极简权限**：仅申请 `android.permission.INTERNET` 一项权限，用于内置浏览器访问目标考评平台。

---

## 🧱 项目架构

代码遵循中文语义命名规范，核心脚本引擎与 Android 界面彻底解耦：

```text
哈基米考评助手/
├── app/src/main/
│   ├── AndroidManifest.xml
│   ├── java/com/tiannvmu/hachimieval/
│   │   ├── 本地配置仓库.java      # SharedPreferences 读写与网址规范化
│   │   ├── 考评脚本内核.java      # 零 Android 依赖的纯 Java → JS 引擎生成器
│   │   └── 主界面.java           # 暗紫原生竖屏界面、25 秒超时防重入状态机与 WebView 容器
│   └── res/
│       ├── mipmap-*/             # 5 档密度圆角与正圆应用图标
│       └── values/strings.xml
└── tests/
    └── 测试_考评脚本内核.mjs       # 编译真实 Java 内核并在 Node.js 多帧 DOM 沙箱中跑行为断言
```

---

## 🧪 运行自动化行为测试

测试脚本会真实调用 `javac`/`java` 编译 `考评脚本内核.java`，导出最终下发给 `WebView` 的 JavaScript 源码，并在零外部依赖的 Node.js 多帧 DOM 沙箱中验证 8 大核心场景（免密登录、验证码门禁中止、嵌套 iframe 满分填表抗干扰、自动保存开关、传统教务单选与否定词防护、匿名诊断零泄露、三跳导航、特殊字符转义）：

```bash
JAVA_HOME=/path/to/jdk-17 node tests/测试_考评脚本内核.mjs
```

---

## 📦 构建 APK

环境要求：JDK 17、Android SDK（API 35 / Build-Tools 35.0.0）、Gradle 8.7（项目已自带 Wrapper）。

1. 在项目根目录新建 `local.properties`（已在 `.gitignore` 中忽略）：
   ```properties
   sdk.dir=/你的/Android/Sdk路径
   ```
2. 执行构建（本机缓存就绪时支持 `--offline` 全离线编译）：
   ```bash
   ./gradlew assembleDebug
   ```
3. 产物位于 `app/build/outputs/apk/debug/app-debug.apk`。

---

## 📄 开源协议

本项目基于 [Apache License 2.0](LICENSE) 开源，仅供个人日常表单填报提效与学习交流使用。

可以直接前往右侧 [**Releases**](https://github.com/tiannvmu/kaoping/releases) 下载 `337 KB` 免依赖安装包体验～如果帮到了你，别忘了给 **瑛姐姐** 点个免费的 Star 哦 ❤️
