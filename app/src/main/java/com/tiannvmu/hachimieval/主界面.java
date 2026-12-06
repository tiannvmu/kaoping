package com.tiannvmu.hachimieval;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.InputType;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.webkit.CookieManager;
import android.webkit.JsPromptResult;
import android.webkit.JsResult;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;
import org.json.JSONTokener;

/**
 * 哈基米考评助手主界面：暗紫猫娘风原生手机竖屏控制区 + 内置桌面自适应 WebView。
 * 仅负责界面展示与状态机编排，所有页面操作脚本统一委托给 {@link 考评脚本内核}。
 */
public class 主界面 extends Activity {

  // 桌面浏览器标识：促使传统校园 PC 考评框架输出完整页面与标准表格
  private static final String 桌面浏览器标识 =
      "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
          + "(KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36";

  // 自动流程总超时保护，防止校园网卡顿时无限轮询
  private static final long 流程总超时毫秒 = 25_000L;

  // 配色常量：深星空暗紫主题
  private static final int 颜色_页面底色 = Color.parseColor("#120D21");

  private static final int 颜色_顶栏底色 = Color.parseColor("#1B142E");

  private static final int 颜色_卡片底色 = Color.parseColor("#251C3D");

  private static final int 颜色_卡片边框 = Color.parseColor("#3E3069");

  private static final int 颜色_输入框底色 = Color.parseColor("#171029");

  private static final int 颜色_输入框边框 = Color.parseColor("#473775");

  private static final int 颜色_主按钮 = Color.parseColor("#8B5CF6");

  private static final int 颜色_主按钮按下 = Color.parseColor("#7C3AED");

  private static final int 颜色_绿按钮 = Color.parseColor("#10B981");

  private static final int 颜色_绿按钮按下 = Color.parseColor("#059669");

  private static final int 颜色_辅按钮 = Color.parseColor("#362A5E");

  private static final int 颜色_辅按钮按下 = Color.parseColor("#463778");

  private static final int 颜色_状态栏条 = Color.parseColor("#1D1633");

  private static final int 颜色_主文字 = Color.parseColor("#F5F3FF");

  private static final int 颜色_副文字 = Color.parseColor("#C4B5FD");

  private static final int 颜色_提示文字 = Color.parseColor("#8B7EB8");

  private enum 流程阶段 {
    空闲,
    等待登录页,
    等待登录跳转,
    导航至考评页
  }

  private 本地配置仓库 配置仓库;

  private Handler 主线程调度器;

  private ScrollView 折叠控制容器;

  private Button 折叠切换按钮;

  private EditText 网址输入框;

  private EditText 学号输入框;

  private EditText 密码输入框;

  private Button 密码显隐按钮;

  private CheckBox 记住账密勾选框;

  private CheckBox 自动保存勾选框;

  private TextView 状态提示文本;

  private WebView 网页视图;

  private boolean 控制面板已展开 = true;

  private boolean 密码当前可见 = false;

  private 流程阶段 当前阶段 = 流程阶段.空闲;

  private int 当前任务序号 = 0;

  private long 流程截止时间戳 = 0L;

  private long 登录提交时间戳 = 0L;

  private boolean 到达考评页后自动填充 = false;


  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    配置仓库 = new 本地配置仓库(this);
    主线程调度器 = new Handler(Looper.getMainLooper());

    配置窗口栏配色();
    setContentView(构建主界面布局());
    回填本地配置();
    初始化网页视图();

    String 初始网址 = 配置仓库.读取平台网址();
    更新状态提示("🟣 哈基米已就位！填好学号密码后点「一键登录并直达考评」就行喵～");
    网页视图.loadUrl(初始网址);
  }


  @Override
  public void onBackPressed() {
    if (网页视图 != null && 网页视图.canGoBack()) {
      网页视图.goBack();
      return;
    }
    super.onBackPressed();
  }


  @Override
  protected void onDestroy() {
    中止当前流程(null);
    if (主线程调度器 != null) {
      主线程调度器.removeCallbacksAndMessages(null);
    }
    if (网页视图 != null) {
      ViewGroup 父容器 = (ViewGroup) 网页视图.getParent();
      if (父容器 != null) {
        父容器.removeView(网页视图);
      }
      网页视图.stopLoading();
      网页视图.setWebChromeClient(null);
      网页视图.setWebViewClient(new WebViewClient());
      网页视图.destroy();
      网页视图 = null;
    }
    super.onDestroy();
  }


  private void 配置窗口栏配色() {
    Window 窗口 = getWindow();
    if (窗口 != null) {
      窗口.setStatusBarColor(颜色_顶栏底色);
      窗口.setNavigationBarColor(颜色_页面底色);
    }
  }


  private View 构建主界面布局() {
    LinearLayout 根容器 = new LinearLayout(this);
    根容器.setOrientation(LinearLayout.VERTICAL);
    根容器.setBackgroundColor(颜色_页面底色);

    根容器.addView(构建顶部工具栏());
    根容器.addView(构建状态提示条());

    折叠控制容器 = 构建可折叠控制面板();
    根容器.addView(折叠控制容器);

    网页视图 = new WebView(this);
    LinearLayout.LayoutParams 网页布局参数 = new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        0,
        1.0f
    );
    网页视图.setLayoutParams(网页布局参数);
    网页视图.setBackgroundColor(Color.WHITE);
    根容器.addView(网页视图);

    return 根容器;
  }


  private View 构建顶部工具栏() {
    LinearLayout 顶栏 = new LinearLayout(this);
    顶栏.setOrientation(LinearLayout.HORIZONTAL);
    顶栏.setGravity(Gravity.CENTER_VERTICAL);
    顶栏.setBackgroundColor(颜色_顶栏底色);
    顶栏.setPadding(转像素(12), 转像素(10), 转像素(10), 转像素(10));

    TextView 标题文本 = new TextView(this);
    标题文本.setText("🟣 哈基米考评助手");
    标题文本.setTextColor(颜色_主文字);
    标题文本.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
    标题文本.setTypeface(Typeface.DEFAULT_BOLD);
    标题文本.setSingleLine(true);
    标题文本.setEllipsize(TextUtils.TruncateAt.END);
    LinearLayout.LayoutParams 标题参数 = new LinearLayout.LayoutParams(
        0,
        ViewGroup.LayoutParams.WRAP_CONTENT,
        1.0f
    );
    顶栏.addView(标题文本, 标题参数);

    折叠切换按钮 = 创建圆角按钮("收起", 颜色_辅按钮, 颜色_辅按钮按下, 12, 36);
    折叠切换按钮.setOnClickListener(视图 -> 切换控制面板折叠状态(!控制面板已展开));
    顶栏.addView(折叠切换按钮, 创建横向间距参数(ViewGroup.LayoutParams.WRAP_CONTENT, 转像素(36), 6, 0));

    Button 返回按钮 = 创建圆角按钮("返回", 颜色_辅按钮, 颜色_辅按钮按下, 12, 36);
    返回按钮.setOnClickListener(视图 -> {
      if (网页视图 != null && 网页视图.canGoBack()) {
        网页视图.goBack();
      } else {
        提示短消息("已经是第一页啦");
      }
    });
    顶栏.addView(返回按钮, 创建横向间距参数(ViewGroup.LayoutParams.WRAP_CONTENT, 转像素(36), 6, 0));

    Button 刷新按钮 = 创建圆角按钮("刷新", 颜色_辅按钮, 颜色_辅按钮按下, 12, 36);
    刷新按钮.setOnClickListener(视图 -> {
      if (网页视图 != null) {
        网页视图.reload();
        更新状态提示("🔄 正在刷新下方网页...");
      }
    });
    顶栏.addView(刷新按钮, 创建横向间距参数(ViewGroup.LayoutParams.WRAP_CONTENT, 转像素(36), 6, 0));

    return 顶栏;
  }


  private View 构建状态提示条() {
    // 放在折叠面板外部，即使收起控制面板扩大网页视野，仍能随时看到哈基米进度播报
    LinearLayout 外框 = new LinearLayout(this);
    外框.setBackgroundColor(颜色_顶栏底色);
    外框.setPadding(转像素(12), 0, 转像素(12), 转像素(8));

    状态提示文本 = new TextView(this);
    状态提示文本.setTextColor(颜色_副文字);
    状态提示文本.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
    状态提示文本.setPadding(转像素(12), 转像素(7), 转像素(12), 转像素(7));
    状态提示文本.setBackground(创建圆角背景(颜色_状态栏条, 颜色_卡片边框, 10, 1));
    外框.addView(状态提示文本, new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT
    ));
    return 外框;
  }


  private ScrollView 构建可折叠控制面板() {
    ScrollView 滚动壳 = new ScrollView(this);
    滚动壳.setBackgroundColor(颜色_页面底色);
    滚动壳.setFillViewport(false);
    滚动壳.setLayoutParams(new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT
    ));

    LinearLayout 卡片外边距 = new LinearLayout(this);
    卡片外边距.setOrientation(LinearLayout.VERTICAL);
    卡片外边距.setPadding(转像素(10), 转像素(6), 转像素(10), 转像素(8));

    LinearLayout 卡片 = new LinearLayout(this);
    卡片.setOrientation(LinearLayout.VERTICAL);
    卡片.setPadding(转像素(12), 转像素(10), 转像素(12), 转像素(10));
    卡片.setBackground(创建圆角背景(颜色_卡片底色, 颜色_卡片边框, 14, 1));

    // 第 1 行：平台网址 + 重设默认按钮
    LinearLayout 网址行 = new LinearLayout(this);
    网址行.setOrientation(LinearLayout.HORIZONTAL);
    网址行.setGravity(Gravity.CENTER_VERTICAL);

    网址输入框 = 创建输入框("考评平台网址（默认青果入口）", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
    网址行.addView(网址输入框, new LinearLayout.LayoutParams(0, 转像素(42), 1.0f));

    Button 重设网址按钮 = 创建圆角按钮("重设默认", 颜色_辅按钮, 颜色_辅按钮按下, 12, 42);
    重设网址按钮.setOnClickListener(视图 -> {
      网址输入框.setText(本地配置仓库.默认平台网址);
      提示短消息("已恢复默认考评网址");
    });
    网址行.addView(重设网址按钮, 创建横向间距参数(ViewGroup.LayoutParams.WRAP_CONTENT, 转像素(42), 8, 0));
    卡片.addView(网址行);

    // 第 2 行：学号 + 密码 + 显隐切换
    LinearLayout 账密行 = new LinearLayout(this);
    账密行.setOrientation(LinearLayout.HORIZONTAL);
    账密行.setGravity(Gravity.CENTER_VERTICAL);
    LinearLayout.LayoutParams 账密行参数 = new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT
    );
    账密行参数.topMargin = 转像素(8);

    学号输入框 = 创建输入框("学号", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
    账密行.addView(学号输入框, new LinearLayout.LayoutParams(0, 转像素(42), 1.0f));

    密码输入框 = 创建输入框("密码", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
    LinearLayout.LayoutParams 密码参数 = new LinearLayout.LayoutParams(0, 转像素(42), 1.0f);
    密码参数.leftMargin = 转像素(8);
    账密行.addView(密码输入框, 密码参数);

    密码显隐按钮 = 创建圆角按钮("显", 颜色_辅按钮, 颜色_辅按钮按下, 12, 42);
    密码显隐按钮.setOnClickListener(视图 -> 切换密码可见状态());
    账密行.addView(密码显隐按钮, 创建横向间距参数(转像素(48), 转像素(42), 6, 0));
    卡片.addView(账密行, 账密行参数);

    // 第 3 行：双勾选开关
    LinearLayout 开关行 = new LinearLayout(this);
    开关行.setOrientation(LinearLayout.HORIZONTAL);
    开关行.setGravity(Gravity.CENTER_VERTICAL);
    LinearLayout.LayoutParams 开关行参数 = new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT
    );
    开关行参数.topMargin = 转像素(6);

    记住账密勾选框 = 创建勾选框("本机记住账密");
    自动保存勾选框 = 创建勾选框("填完自动点保存");
    开关行.addView(记住账密勾选框, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));
    开关行.addView(自动保存勾选框, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));
    卡片.addView(开关行, 开关行参数);

    // 第 4 行：主行动按钮
    Button 一键登录按钮 = 创建圆角按钮("🚀 一键登录并直达考评", 颜色_主按钮, 颜色_主按钮按下, 15, 48);
    一键登录按钮.setTypeface(Typeface.DEFAULT_BOLD);
    一键登录按钮.setOnClickListener(视图 -> 启动一键登录并直达考评());
    LinearLayout.LayoutParams 主按钮参数 = new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        转像素(48)
    );
    主按钮参数.topMargin = 转像素(8);
    卡片.addView(一键登录按钮, 主按钮参数);

    // 第 5 行：三大快捷分步操作按钮
    LinearLayout 快捷行 = new LinearLayout(this);
    快捷行.setOrientation(LinearLayout.HORIZONTAL);
    LinearLayout.LayoutParams 快捷行参数 = new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT
    );
    快捷行参数.topMargin = 转像素(8);

    Button 进考评按钮 = 创建圆角按钮("🧭 进考评页", 颜色_辅按钮, 颜色_辅按钮按下, 12.5f, 44);
    进考评按钮.setOnClickListener(视图 -> 启动仅导航至考评页());
    快捷行.addView(进考评按钮, new LinearLayout.LayoutParams(0, 转像素(44), 1.0f));

    Button 填充按钮 = 创建圆角按钮("✨ 一键填满分最优", 颜色_绿按钮, 颜色_绿按钮按下, 12.5f, 44);
    填充按钮.setTypeface(Typeface.DEFAULT_BOLD);
    填充按钮.setOnClickListener(视图 -> 手动触发一键最优填充());
    LinearLayout.LayoutParams 填充参数 = new LinearLayout.LayoutParams(0, 转像素(44), 1.25f);
    填充参数.leftMargin = 转像素(6);
    填充参数.rightMargin = 转像素(6);
    快捷行.addView(填充按钮, 填充参数);

    Button 保存按钮 = 创建圆角按钮("💾 点保存", 颜色_辅按钮, 颜色_辅按钮按下, 12.5f, 44);
    保存按钮.setOnClickListener(视图 -> 手动触发点保存());
    快捷行.addView(保存按钮, new LinearLayout.LayoutParams(0, 转像素(44), 0.85f));
    卡片.addView(快捷行, 快捷行参数);

    // 第 6 行：极客匿名诊断按钮 + 安全提示说明
    LinearLayout 底部行 = new LinearLayout(this);
    底部行.setOrientation(LinearLayout.HORIZONTAL);
    底部行.setGravity(Gravity.CENTER_VERTICAL);
    LinearLayout.LayoutParams 底部行参数 = new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT
    );
    底部行参数.topMargin = 转像素(8);

    Button 诊断按钮 = 创建圆角按钮("📋 复制匿名诊断", 颜色_状态栏条, 颜色_辅按钮, 11.5f, 36);
    诊断按钮.setTextColor(颜色_副文字);
    诊断按钮.setOnClickListener(视图 -> 复制匿名诊断信息());
    底部行.addView(诊断按钮, new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.WRAP_CONTENT,
        转像素(36)
    ));

    TextView 合规提示 = new TextView(this);
    合规提示.setText("遇验证码自动停手 · 诊断不含账密");
    合规提示.setTextColor(颜色_提示文字);
    合规提示.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
    合规提示.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
    LinearLayout.LayoutParams 提示参数 = new LinearLayout.LayoutParams(
        0,
        ViewGroup.LayoutParams.WRAP_CONTENT,
        1.0f
    );
    提示参数.leftMargin = 转像素(8);
    底部行.addView(合规提示, 提示参数);
    卡片.addView(底部行, 底部行参数);

    卡片外边距.addView(卡片);
    滚动壳.addView(卡片外边距);
    return 滚动壳;
  }


  private void 回填本地配置() {
    网址输入框.setText(配置仓库.读取平台网址());
    记住账密勾选框.setChecked(配置仓库.读取是否记住账密());
    学号输入框.setText(配置仓库.读取学号());
    密码输入框.setText(配置仓库.读取密码());
    自动保存勾选框.setChecked(配置仓库.读取是否自动保存());
  }


  private void 保存当前表单配置() {
    配置仓库.保存全部配置(
        读取输入文本(网址输入框),
        记住账密勾选框.isChecked(),
        读取输入文本(学号输入框),
        读取输入文本(密码输入框),
        自动保存勾选框.isChecked(),
        配置仓库.读取默认评语()
    );
  }


  private void 初始化网页视图() {
    WebSettings 网页设置 = 网页视图.getSettings();
    网页设置.setJavaScriptEnabled(true);
    网页设置.setDomStorageEnabled(true);
    网页设置.setDatabaseEnabled(true);
    网页设置.setJavaScriptCanOpenWindowsAutomatically(true);
    网页设置.setUseWideViewPort(true);
    网页设置.setLoadWithOverviewMode(true);
    网页设置.setSupportZoom(true);
    网页设置.setBuiltInZoomControls(true);
    网页设置.setDisplayZoomControls(false);
    网页设置.setUserAgentString(桌面浏览器标识);

    CookieManager 饼干管理 = CookieManager.getInstance();
    饼干管理.setAcceptCookie(true);
    饼干管理.setAcceptThirdPartyCookies(网页视图, true);

    网页视图.setWebViewClient(new WebViewClient() {
      @Override
      public boolean shouldOverrideUrlLoading(WebView 视图, WebResourceRequest 请求) {
        return false;
      }

      @Override
      public void onPageFinished(WebView 视图, String 网址) {
        super.onPageFinished(视图, 网址);
        final int 捕获序号 = 当前任务序号;
        if (当前阶段 == 流程阶段.等待登录页) {
          // 留出 350ms 等待青果页面 onload 初始化验证码标志等脚本执行完毕
          主线程调度器.postDelayed(() -> 尝试执行自动登录(捕获序号), 350L);
        } else if (当前阶段 == 流程阶段.等待登录跳转) {
          当前阶段 = 流程阶段.导航至考评页;
          主线程调度器.postDelayed(() -> 推进导航步骤(捕获序号), 500L);
        }
      }

      @Override
      public void onReceivedError(
          WebView 视图,
          WebResourceRequest 请求,
          WebResourceError 错误
      ) {
        super.onReceivedError(视图, 请求, 错误);
        if (请求 != null && 请求.isForMainFrame() && 当前阶段 != 流程阶段.空闲) {
          CharSequence 错误说明 = 错误 != null ? 错误.getDescription() : "网络连接失败";
          中止当前流程("⚠️ 网页加载受阻（" + 错误说明 + "），请检查校园网或网址后重试～");
        }
      }
    });

    网页视图.setWebChromeClient(new WebChromeClient() {
      @Override
      public boolean onJsAlert(WebView 视图, String 网址, String 消息, JsResult 结果) {
        if (isFinishing() || isDestroyed()) {
          结果.cancel();
          return true;
        }
        new AlertDialog.Builder(主界面.this)
            .setTitle("网页提示")
            .setMessage(消息)
            .setPositiveButton("知道了", (弹窗, 按钮) -> 结果.confirm())
            .setOnCancelListener(弹窗 -> 结果.cancel())
            .show();
        return true;
      }

      @Override
      public boolean onJsConfirm(WebView 视图, String 网址, String 消息, JsResult 结果) {
        if (isFinishing() || isDestroyed()) {
          结果.cancel();
          return true;
        }
        new AlertDialog.Builder(主界面.this)
            .setTitle("网页确认")
            .setMessage(消息)
            .setPositiveButton("确定", (弹窗, 按钮) -> 结果.confirm())
            .setNegativeButton("取消", (弹窗, 按钮) -> 结果.cancel())
            .setOnCancelListener(弹窗 -> 结果.cancel())
            .show();
        return true;
      }

      @Override
      public boolean onJsPrompt(
          WebView 视图,
          String 网址,
          String 消息,
          String 默认值,
          JsPromptResult 结果
      ) {
        if (isFinishing() || isDestroyed()) {
          结果.cancel();
          return true;
        }
        EditText 弹窗输入框 = new EditText(主界面.this);
        弹窗输入框.setText(默认值 == null ? "" : 默认值);
        new AlertDialog.Builder(主界面.this)
            .setTitle("网页输入")
            .setMessage(消息)
            .setView(弹窗输入框)
            .setPositiveButton("确定", (弹窗, 按钮) -> 结果.confirm(弹窗输入框.getText().toString()))
            .setNegativeButton("取消", (弹窗, 按钮) -> 结果.cancel())
            .setOnCancelListener(弹窗 -> 结果.cancel())
            .show();
        return true;
      }
    });
  }


  private void 启动一键登录并直达考评() {
    String 网址 = 本地配置仓库.规范化网址(读取输入文本(网址输入框));
    String 学号 = 读取输入文本(学号输入框).trim();
    String 密码 = 读取输入文本(密码输入框);

    if (学号.isEmpty() || 密码.isEmpty()) {
      更新状态提示("😿 主人还没填全学号或密码呢～填好再点我出发！");
      提示短消息("请先输入学号和密码");
      return;
    }

    网址输入框.setText(网址);
    保存当前表单配置();
    切换控制面板折叠状态(false);

    int 新序号 = 开始新流程(流程阶段.等待登录页, true);
    更新状态提示("🚀 正在打开考评平台，哈基米准备帮你自动登录并直达考评页...");

    String 当前网址 = 网页视图.getUrl();
    if (当前网址 != null && 当前网址.startsWith(网址)) {
      // 已位于目标平台时直接尝试登录，省去一次重复加载
      主线程调度器.postDelayed(() -> 尝试执行自动登录(新序号), 180L);
    } else {
      网页视图.loadUrl(网址);
      // 兜底触发：防范部分老旧 frameset 页面迟迟不派发 onPageFinished
      主线程调度器.postDelayed(() -> {
        if (任务有效(新序号) && 当前阶段 == 流程阶段.等待登录页) {
          尝试执行自动登录(新序号);
        }
      }, 2400L);
    }
  }


  private void 启动仅导航至考评页() {
    保存当前表单配置();
    int 新序号 = 开始新流程(流程阶段.导航至考评页, false);
    更新状态提示("🧭 哈基米正在帮主人找「主控」和「辅导员考评」入口...");
    推进导航步骤(新序号);
  }


  private void 手动触发一键最优填充() {
    保存当前表单配置();
    中止当前流程(null);
    int 序号 = 当前任务序号;
    更新状态提示("✨ 正在扫描页面与所有嵌套 iframe，准备一键填满分最优...");
    执行一键最优填充(序号);
  }


  private void 手动触发点保存() {
    if (网页视图 == null) {
      return;
    }
    更新状态提示("💾 正在查找当前页面的保存按钮...");
    String 脚本 = 考评脚本内核.生成点击保存脚本();
    网页视图.evaluateJavascript(脚本, 原始值 -> {
      JSONObject 结果 = 解析Js返回Json(原始值);
      if (结果 == null) {
        更新状态提示("⚠️ 未能读取保存结果，请直接点击网页中的保存按钮～");
        return;
      }
      boolean 已点 = 结果.optBoolean("已触发保存", false);
      String 消息 = 结果.optString("消息", "");
      更新状态提示((已点 ? "✅ " : "😿 ") + 消息);
      提示短消息(消息);
    });
  }


  private void 复制匿名诊断信息() {
    if (网页视图 == null) {
      return;
    }
    String 脚本 = 考评脚本内核.生成匿名诊断脚本();
    网页视图.evaluateJavascript(脚本, 原始值 -> {
      String 诊断正文 = 拆包Js返回字符串(原始值);
      if (诊断正文 == null || 诊断正文.trim().isEmpty()) {
        提示短消息("暂未获取到页面骨架信息");
        return;
      }
      ClipboardManager 剪贴板 = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
      if (剪贴板 != null) {
        剪贴板.setPrimaryClip(ClipData.newPlainText("哈基米匿名诊断", 诊断正文));
        更新状态提示("📋 已复制匿名页面结构骨架到剪贴板（已脱敏，不含账密与输入内容）");
        提示短消息("已复制匿名诊断");
      }
    });
  }


  private void 尝试执行自动登录(final int 任务序号) {
    if (!任务有效(任务序号) || 当前阶段 != 流程阶段.等待登录页) {
      return;
    }
    if (检查并处理超时(任务序号)) {
      return;
    }

    String 学号 = 读取输入文本(学号输入框).trim();
    String 密码 = 读取输入文本(密码输入框);
    String 登录脚本 = 考评脚本内核.生成自动登录脚本(学号, 密码);

    网页视图.evaluateJavascript(登录脚本, 原始值 -> {
      if (!任务有效(任务序号) || 当前阶段 != 流程阶段.等待登录页) {
        return;
      }
      JSONObject 结果 = 解析Js返回Json(原始值);
      if (结果 == null) {
        主线程调度器.postDelayed(() -> 尝试执行自动登录(任务序号), 1000L);
        return;
      }

      String 状态 = 结果.optString("状态", "");
      String 消息 = 结果.optString("消息", "");

      if ("需要验证码".equals(状态)) {
        中止当前流程("⚠️ " + 消息 + "（完成后点上方展开或「🧭 进考评页」继续喵～）");
        return;
      }

      if ("已提交".equals(状态)) {
        当前阶段 = 流程阶段.等待登录跳转;
        登录提交时间戳 = SystemClock.elapsedRealtime();
        更新状态提示("✅ " + 消息 + "，正在等系统跳进主页...");
        // 双保险：若登录后通过局部跳转未触发主帧 onPageFinished，也由定时轮询接管
        主线程调度器.postDelayed(() -> {
          if (任务有效(任务序号) && 当前阶段 == 流程阶段.等待登录跳转) {
            当前阶段 = 流程阶段.导航至考评页;
            推进导航步骤(任务序号);
          }
        }, 1600L);
        return;
      }

      if ("非登录页".equals(状态)) {
        当前阶段 = 流程阶段.导航至考评页;
        更新状态提示("🟢 看起来已经登录过啦，直接帮主人找考评入口...");
        推进导航步骤(任务序号);
        return;
      }

      主线程调度器.postDelayed(() -> 尝试执行自动登录(任务序号), 1000L);
    });
  }


  private void 推进导航步骤(final int 任务序号) {
    if (!任务有效(任务序号) || 当前阶段 != 流程阶段.导航至考评页) {
      return;
    }
    if (检查并处理超时(任务序号)) {
      return;
    }

    String 导航脚本 = 考评脚本内核.生成导航到考评页脚本();
    网页视图.evaluateJavascript(导航脚本, 原始值 -> {
      if (!任务有效(任务序号) || 当前阶段 != 流程阶段.导航至考评页) {
        return;
      }
      JSONObject 结果 = 解析Js返回Json(原始值);
      if (结果 == null) {
        主线程调度器.postDelayed(() -> 推进导航步骤(任务序号), 1200L);
        return;
      }

      String 状态 = 结果.optString("状态", "");
      String 消息 = 结果.optString("消息", "");

      if ("已在考评页".equals(状态)) {
        boolean 自动填 = 到达考评页后自动填充;
        中止当前流程(null);
        if (自动填) {
          更新状态提示("🎯 已抵达考评页面！哈基米立刻帮你一键填满分最优～");
          执行一键最优填充(当前任务序号);
        } else {
          更新状态提示("🎯 已抵达考评页面啦！点「✨ 一键填满分最优」即可开填～");
        }
        return;
      }

      if ("已点辅导员考评".equals(状态) || "已点主控".equals(状态)) {
        更新状态提示("🧭 " + 消息);
        主线程调度器.postDelayed(() -> 推进导航步骤(任务序号), 1400L);
        return;
      }

      if ("在登录页".equals(状态)) {
        long 距提交毫秒 = SystemClock.elapsedRealtime() - 登录提交时间戳;
        if (登录提交时间戳 > 0L && 距提交毫秒 < 3800L) {
          主线程调度器.postDelayed(() -> 推进导航步骤(任务序号), 1000L);
        } else {
          中止当前流程("⚠️ 网页仍停留在登录页，请检查学号密码或下方是否弹出验证码提示～");
        }
        return;
      }

      更新状态提示("⏳ " + 消息);
      主线程调度器.postDelayed(() -> 推进导航步骤(任务序号), 1200L);
    });
  }


  private void 执行一键最优填充(final int 任务序号) {
    if (网页视图 == null) {
      return;
    }
    boolean 自动保存 = 自动保存勾选框.isChecked();
    String 默认评语 = 配置仓库.读取默认评语();
    String 填充脚本 = 考评脚本内核.生成一键最优填充脚本(自动保存, 默认评语);

    网页视图.evaluateJavascript(填充脚本, 原始值 -> {
      if (任务序号 != 当前任务序号) {
        return;
      }
      JSONObject 结果 = 解析Js返回Json(原始值);
      if (结果 == null) {
        更新状态提示("⚠️ 未能解析页面填充反馈，请确认当前已打开考评表～");
        return;
      }

      int 数字框 = 结果.optInt("填充数字框", 0);
      int 下拉框 = 结果.optInt("填充下拉框", 0);
      int 单选组 = 结果.optInt("填充单选组", 0);
      int 评语数 = 结果.optInt("填充评语", 0);
      int 帧数 = 结果.optInt("扫描帧数", 1);
      boolean 已保存 = 结果.optBoolean("已触发保存", false);
      int 总计 = 数字框 + 下拉框 + 单选组 + 评语数;

      if (总计 == 0) {
        更新状态提示("😿 扫了 " + 帧数 + " 个页面帧，暂未发现可填的考评项（请确认已进入具体考评表）");
        return;
      }

      StringBuilder 播报 = new StringBuilder();
      播报.append("🎉 填好啦！数字框 ").append(数字框)
          .append(" · 下拉 ").append(下拉框)
          .append(" · 单选 ").append(单选组);
      if (评语数 > 0) {
        播报.append(" · 评语 ").append(评语数);
      }
      if (已保存) {
        播报.append("（已自动点保存）");
      } else {
        播报.append("（扫一眼没问题就点保存喵～）");
      }
      更新状态提示(播报.toString());
    });
  }


  private int 开始新流程(流程阶段 新阶段, boolean 到达自动填充) {
    当前任务序号++;
    当前阶段 = 新阶段;
    到达考评页后自动填充 = 到达自动填充;
    流程截止时间戳 = SystemClock.elapsedRealtime() + 流程总超时毫秒;
    登录提交时间戳 = 0L;
    return 当前任务序号;
  }


  private void 中止当前流程(String 提示文案) {
    当前任务序号++;
    当前阶段 = 流程阶段.空闲;
    到达考评页后自动填充 = false;
    if (提示文案 != null) {
      更新状态提示(提示文案);
    }
  }


  private boolean 任务有效(int 任务序号) {
    return 网页视图 != null && !isFinishing() && !isDestroyed() && 任务序号 == 当前任务序号;
  }


  private boolean 检查并处理超时(int 任务序号) {
    if (SystemClock.elapsedRealtime() > 流程截止时间戳) {
      中止当前流程("⏰ 页面响应超过 25 秒已自动停手，主人手动点开考评表后直接点「✨ 一键填满分最优」就行～");
      return true;
    }
    return !任务有效(任务序号);
  }


  private void 切换控制面板折叠状态(boolean 展开) {
    控制面板已展开 = 展开;
    折叠控制容器.setVisibility(展开 ? View.VISIBLE : View.GONE);
    折叠切换按钮.setText(展开 ? "收起" : "展开");
  }


  private void 切换密码可见状态() {
    密码当前可见 = !密码当前可见;
    int 光标位置 = 密码输入框.getSelectionEnd();
    if (密码当前可见) {
      密码输入框.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
      密码显隐按钮.setText("隐");
    } else {
      密码输入框.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
      密码显隐按钮.setText("显");
    }
    if (光标位置 >= 0 && 光标位置 <= 密码输入框.length()) {
      密码输入框.setSelection(光标位置);
    }
  }


  private void 更新状态提示(String 文本) {
    if (状态提示文本 != null) {
      状态提示文本.setText(文本);
    }
  }


  private void 提示短消息(String 文本) {
    Toast.makeText(this, 文本, Toast.LENGTH_SHORT).show();
  }


  private String 读取输入文本(EditText 输入框) {
    return 输入框.getText() == null ? "" : 输入框.getText().toString();
  }


  private String 拆包Js返回字符串(String 原始回调值) {
    if (原始回调值 == null || "null".equals(原始回调值)) {
      return null;
    }
    try {
      Object 解出值 = new JSONTokener(原始回调值).nextValue();
      return 解出值 == null ? null : String.valueOf(解出值);
    } catch (Exception 异常) {
      return 原始回调值;
    }
  }


  private JSONObject 解析Js返回Json(String 原始回调值) {
    String 拆包后 = 拆包Js返回字符串(原始回调值);
    if (拆包后 == null || 拆包后.trim().isEmpty()) {
      return null;
    }
    try {
      return new JSONObject(拆包后);
    } catch (Exception 异常) {
      return null;
    }
  }


  private EditText 创建输入框(String 提示语, int 输入类型) {
    EditText 输入框 = new EditText(this);
    输入框.setHint(提示语);
    输入框.setHintTextColor(颜色_提示文字);
    输入框.setTextColor(颜色_主文字);
    输入框.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
    输入框.setSingleLine(true);
    输入框.setInputType(输入类型);
    输入框.setPadding(转像素(10), 转像素(6), 转像素(10), 转像素(6));
    输入框.setBackground(创建圆角背景(颜色_输入框底色, 颜色_输入框边框, 10, 1));
    return 输入框;
  }


  private CheckBox 创建勾选框(String 标题) {
    CheckBox 勾选框 = new CheckBox(this);
    勾选框.setText(标题);
    勾选框.setTextColor(颜色_主文字);
    勾选框.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
    勾选框.setButtonTintList(ColorStateList.valueOf(颜色_主按钮));
    return 勾选框;
  }


  private Button 创建圆角按钮(
      String 文案,
      int 默认颜色,
      int 按下颜色,
      float 字号Sp,
      int 最小高度Dp
  ) {
    Button 按钮 = new Button(this);
    按钮.setText(文案);
    按钮.setTextColor(颜色_主文字);
    按钮.setTextSize(TypedValue.COMPLEX_UNIT_SP, 字号Sp);
    按钮.setAllCaps(false);
    按钮.setMinimumHeight(转像素(最小高度Dp));
    按钮.setMinHeight(转像素(最小高度Dp));
    按钮.setMinWidth(0);
    按钮.setMinimumWidth(0);
    按钮.setPadding(转像素(10), 0, 转像素(10), 0);
    按钮.setGravity(Gravity.CENTER);

    StateListDrawable 状态背景 = new StateListDrawable();
    状态背景.addState(
        new int[]{android.R.attr.state_pressed},
        创建圆角背景(按下颜色, 0, 10, 0)
    );
    状态背景.addState(
        new int[]{},
        创建圆角背景(默认颜色, 0, 10, 0)
    );
    按钮.setBackground(状态背景);
    return 按钮;
  }


  private GradientDrawable 创建圆角背景(int 填充色, int 边框色, int 圆角Dp, int 边框宽度Dp) {
    GradientDrawable 图形 = new GradientDrawable();
    图形.setShape(GradientDrawable.RECTANGLE);
    图形.setCornerRadius(转像素(圆角Dp));
    图形.setColor(填充色);
    if (边框宽度Dp > 0 && 边框色 != 0) {
      图形.setStroke(转像素(边框宽度Dp), 边框色);
    }
    return 图形;
  }


  private LinearLayout.LayoutParams 创建横向间距参数(int 宽, int 高, int 左间距Dp, int 右间距Dp) {
    LinearLayout.LayoutParams 参数 = new LinearLayout.LayoutParams(宽, 高);
    参数.leftMargin = 转像素(左间距Dp);
    参数.rightMargin = 转像素(右间距Dp);
    return 参数;
  }


  private int 转像素(int 密度无关像素) {
    float 密度 = getResources().getDisplayMetrics().density;
    return Math.round(密度无关像素 * 密度);
  }
}
