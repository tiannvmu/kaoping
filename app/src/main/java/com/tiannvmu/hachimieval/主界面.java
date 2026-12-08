package com.tiannvmu.hachimieval;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.ClipDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.os.SystemClock;
import android.text.InputType;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.webkit.CookieManager;
import android.webkit.JsPromptResult;
import android.webkit.JsResult;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONTokener;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 哈基米考评助手 v2.1 主界面：双端口隔离防呆 + 一键全自动通关控制台 + 多窗 WebView 栈。
 * 界面仅负责交互呈现与状态机调度，单飞锁/网址迁移/弹窗策略/菜单冷却/空列表稳定确认统一委托给
 * {@link 全自动规则引擎}，所有网页 DOM 读写统一委托给 {@link 考评脚本内核}。
 */
public class 主界面 extends Activity {

  // 桌面浏览器标识：促使校园 PC 端教务/学工系统完整渲染标准表格与入口按钮
  private static final String 桌面浏览器标识 =
      "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
          + "(KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36";

  // 单个业务大阶段超时上限（点普通菜单不重置超时，防止慢站或异常页无限挂起）
  private static final long 单步超时毫秒 = 32_000L;

  // 在飞 evaluateJavascript 回调看门狗时长，防页面跳转/销毁吞回调导致单飞锁永久死锁
  private static final long 在飞回调看门狗超时毫秒 = 8_000L;

  // 多窗口栈最大层数上限，防范异常页面连续 window.open 造成内存膨胀
  private static final int 最大网页栈深度 = 4;

  // 配色常量：暗夜霓虹紫主题
  private static final int 颜色_页面底色 = Color.parseColor("#110C20");

  private static final int 颜色_顶栏底色 = Color.parseColor("#19122D");

  private static final int 颜色_卡片底色 = Color.parseColor("#231A3B");

  private static final int 颜色_卡片边框 = Color.parseColor("#3D2E6A");

  private static final int 颜色_深层面板 = Color.parseColor("#19122E");

  private static final int 颜色_输入框底色 = Color.parseColor("#140E26");

  private static final int 颜色_输入框边框 = Color.parseColor("#4A397A");

  private static final int 颜色_霓虹主紫 = Color.parseColor("#8B5CF6");

  private static final int 颜色_霓虹主紫按下 = Color.parseColor("#7C3AED");

  private static final int 颜色_霓虹高光 = Color.parseColor("#A855F7");

  private static final int 颜色_标签边框亮 = Color.parseColor("#D8B4FE");

  private static final int 颜色_翡翠绿 = Color.parseColor("#10B981");

  private static final int 颜色_翡翠绿按下 = Color.parseColor("#059669");

  private static final int 颜色_警示红 = Color.parseColor("#EF4444");

  private static final int 颜色_警示红按下 = Color.parseColor("#DC2626");

  private static final int 颜色_辅按钮 = Color.parseColor("#34285C");

  private static final int 颜色_辅按钮按下 = Color.parseColor("#453678");

  private static final int 颜色_状态栏条 = Color.parseColor("#1E1636");

  private static final int 颜色_主文字 = Color.parseColor("#F5F3FF");

  private static final int 颜色_副文字 = Color.parseColor("#DDD6FE");

  private static final int 颜色_提示文字 = Color.parseColor("#9B8CC7");

  private static final int 颜色_未激活胶囊 = Color.parseColor("#2A2047");

  private enum 流程阶段 {
    空闲,
    全自动_核对入口,
    全自动_尝试登录,
    全自动_等待登录结果,
    全自动_寻路导航,
    全自动_填表提交,
    全自动_等待提交回执,
    手动_等待登录页,
    手动_等待登录跳转,
    手动_导航至目标页
  }

  private 本地配置仓库 配置仓库;

  private final 全自动规则引擎.全自动熔断器 熔断器 = new 全自动规则引擎.全自动熔断器();

  private final 全自动规则引擎.单飞任务协调器 单飞协调器 = new 全自动规则引擎.单飞任务协调器();

  private final List<WebView> 网页视图栈 = new ArrayList<>();

  private Handler 主线程调度器;

  // 唯一主循环定时槽：任何新定时任务挂载前强制清除旧槽位，杜绝轮询裂变
  private Runnable 待执行主任务 = null;

  // 专用于在飞 evaluateJavascript 回调兜底的 8 秒看门狗与对应在飞窗口引用
  private Runnable 在飞看门狗任务 = null;

  private WebView 当前在飞网页视图 = null;

  private ScrollView 折叠控制容器;

  private Button 折叠切换按钮;

  private TextView 端口徽章文本;

  private TextView 战绩统计文本;

  private TextView[] 阶段胶囊列表;

  private ProgressBar 通关进度条;

  private TextView 播报状态文本;

  private LinearLayout 悬浮急刹条容器;

  private Button 老师评教标签;

  private Button 辅导员打分标签;

  private EditText 学号输入框;

  private EditText 密码输入框;

  private Button 密码显隐按钮;

  private CheckBox 记住账密勾选框;

  private TextView 好评预览快捷文本;

  private Button 主全自动按钮;

  private Button 高级抽屉切换按钮;

  private LinearLayout 高级抽屉容器;

  private TextView 网址小节标题;

  private EditText 网址输入框;

  private EditText 好评语输入框;

  private CheckBox 自动提交勾选框;

  private CheckBox 自动连评勾选框;

  private CheckBox 防全选一样勾选框;

  private FrameLayout 网页栈容器;

  private String 当前场景 = 本地配置仓库.场景_老师评教;

  private boolean 正在初始化界面 = true;

  private boolean 控制面板已展开 = true;

  private boolean 高级抽屉已展开 = false;

  private boolean 密码当前可见 = false;

  private 流程阶段 当前阶段 = 流程阶段.空闲;

  private boolean 全自动运行中 = false;

  private int 当前提交轮次 = 0;

  private long 单步截止时间戳 = 0L;

  private long 全自动启动时间戳 = 0L;

  private long 登录提交时间戳 = 0L;

  private boolean 本轮全自动已登录过 = false;

  private boolean 本门强制防同档微调 = false;

  private boolean 本门已获明确成功回执 = false;

  private String 当前表单指纹 = "";

  private String 最近已提交指纹 = "";

  private int 提交后同页等待计数 = 0;


  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    配置仓库 = new 本地配置仓库(this);
    主线程调度器 = new Handler(Looper.getMainLooper());

    View 根布局 = 构建主界面布局();
    setContentView(根布局);
    配置窗口栏配色();
    绑定系统安全区避让(根布局);
    回填本地配置();
    初始化主网页视图();

    String 初始网址 = 配置仓库.读取场景入口网址(当前场景);
    更新空闲态看板();
    加载主窗口网址(初始网址);
  }


  @Override
  public void onBackPressed() {
    if (全自动运行中 || 当前阶段 != 流程阶段.空闲) {
      中止当前流程("⏹ 已按返回键，自动流程已暂停～", 0, 0);
    }
    if (执行网页后退或关闭子窗()) {
      return;
    }
    super.onBackPressed();
  }


  @Override
  protected void onDestroy() {
    中止当前流程(null, 0, 0);
    if (主线程调度器 != null) {
      主线程调度器.removeCallbacksAndMessages(null);
    }
    销毁全部网页视图();
    super.onDestroy();
  }


  @SuppressWarnings("deprecation")
  private void 配置窗口栏配色() {
    Window 窗口 = getWindow();
    if (窗口 == null) {
      return;
    }
    // 窗口底色与暗紫顶栏保持一致，避免 Android 15 Edge-to-Edge 在状态栏区域透出白边
    窗口.setBackgroundDrawable(new ColorDrawable(颜色_顶栏底色));
    窗口.setStatusBarColor(颜色_顶栏底色);
    窗口.setNavigationBarColor(颜色_页面底色);
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      // 深紫底色下显式保持状态栏与导航栏亮色图标，防止部分系统误切深色图标看不清
      WindowInsetsController 系统栏控制器 = 窗口.getInsetsController();
      if (系统栏控制器 != null) {
        系统栏控制器.setSystemBarsAppearance(
            0,
            WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
        );
      }
    }
  }


  @SuppressWarnings("deprecation")
  private void 绑定系统安全区避让(View 根容器) {
    // 适配 Android 15 (targetSdk 35) 强制 Edge-to-Edge，按系统安全区留白防状态栏和手势条压挡界面
    根容器.setOnApplyWindowInsetsListener((视图, 原始内距) -> {
      int 左安全距;
      int 上安全距;
      int 右安全距;
      int 下安全距;
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        Insets 安全内距 = 原始内距.getInsets(
            WindowInsets.Type.systemBars()
                | WindowInsets.Type.displayCutout()
                | WindowInsets.Type.ime()
        );
        左安全距 = 安全内距.left;
        上安全距 = 安全内距.top;
        右安全距 = 安全内距.right;
        下安全距 = 安全内距.bottom;
      } else {
        左安全距 = 原始内距.getSystemWindowInsetLeft();
        上安全距 = 原始内距.getSystemWindowInsetTop();
        右安全距 = 原始内距.getSystemWindowInsetRight();
        下安全距 = 原始内距.getSystemWindowInsetBottom();
      }
      // 直接按系统安全区覆写根容器内距而非叠加，避免旋屏或键盘反复弹收时留白叠加错位
      视图.setPadding(左安全距, 上安全距, 右安全距, 下安全距);
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        return WindowInsets.CONSUMED;
      }
      return 原始内距.consumeSystemWindowInsets();
    });
    根容器.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
      @Override
      public void onViewAttachedToWindow(View 视图) {
        视图.requestApplyInsets();
      }

      @Override
      public void onViewDetachedFromWindow(View 视图) {
      }
    });
    根容器.requestApplyInsets();
  }


  private View 构建主界面布局() {
    LinearLayout 根容器 = new LinearLayout(this);
    根容器.setOrientation(LinearLayout.VERTICAL);
    // 根容器采用深紫顶栏底色，让顶部状态栏安全区与顶栏无缝融为一体
    根容器.setBackgroundColor(颜色_顶栏底色);

    根容器.addView(构建顶部工具栏());
    根容器.addView(构建实时进度播报卡());
    根容器.addView(构建悬浮急刹条());

    折叠控制容器 = 构建可折叠控制面板();
    根容器.addView(折叠控制容器);

    网页栈容器 = new FrameLayout(this);
    LinearLayout.LayoutParams 栈容器参数 = new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        0,
        1.0f
    );
    网页栈容器.setLayoutParams(栈容器参数);
    网页栈容器.setBackgroundColor(Color.WHITE);
    根容器.addView(网页栈容器);

    return 根容器;
  }


  private View 构建顶部工具栏() {
    LinearLayout 顶栏 = new LinearLayout(this);
    顶栏.setOrientation(LinearLayout.HORIZONTAL);
    顶栏.setGravity(Gravity.CENTER_VERTICAL);
    顶栏.setBackgroundColor(颜色_顶栏底色);
    顶栏.setPadding(转像素(12), 转像素(8), 转像素(10), 转像素(6));

    TextView 标题文本 = new TextView(this);
    标题文本.setText("🟣 哈基米考评助手 v2.1");
    标题文本.setTextColor(颜色_主文字);
    标题文本.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
    标题文本.setTypeface(Typeface.DEFAULT_BOLD);
    标题文本.setSingleLine(true);
    标题文本.setEllipsize(TextUtils.TruncateAt.END);
    顶栏.addView(标题文本, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

    折叠切换按钮 = 创建圆角按钮("收起", 颜色_辅按钮, 颜色_辅按钮按下, 12, 32);
    折叠切换按钮.setOnClickListener(视图 -> 切换控制面板折叠状态(!控制面板已展开));
    顶栏.addView(折叠切换按钮, 创建横向间距参数(ViewGroup.LayoutParams.WRAP_CONTENT, 转像素(32), 6, 0));

    Button 返回按钮 = 创建圆角按钮("返回", 颜色_辅按钮, 颜色_辅按钮按下, 12, 32);
    返回按钮.setOnClickListener(视图 -> {
      if (全自动运行中 || 当前阶段 != 流程阶段.空闲) {
        中止当前流程("⏹ 已手动返回，自动流程已安全停机～", 0, 0);
      }
      if (!执行网页后退或关闭子窗()) {
        提示短消息("已经是第一页啦");
      }
    });
    顶栏.addView(返回按钮, 创建横向间距参数(ViewGroup.LayoutParams.WRAP_CONTENT, 转像素(32), 6, 0));

    Button 刷新按钮 = 创建圆角按钮("刷新", 颜色_辅按钮, 颜色_辅按钮按下, 12, 32);
    刷新按钮.setOnClickListener(视图 -> {
      中止当前流程("🔄 已刷新当前学校网页，准备就绪～", 0, 0);
      WebView 活动页 = 获取当前活动网页();
      if (活动页 != null) {
        活动页.reload();
      }
    });
    顶栏.addView(刷新按钮, 创建横向间距参数(ViewGroup.LayoutParams.WRAP_CONTENT, 转像素(32), 6, 0));

    return 顶栏;
  }


  private View 构建实时进度播报卡() {
    // 常驻在顶部工具栏下方：哪怕折叠面板拉满网页视野，也能实时欣赏 5 阶段全自动进度与计数
    LinearLayout 外框 = new LinearLayout(this);
    外框.setOrientation(LinearLayout.VERTICAL);
    外框.setBackgroundColor(颜色_顶栏底色);
    外框.setPadding(转像素(10), 转像素(2), 转像素(10), 转像素(8));

    LinearLayout 卡片 = new LinearLayout(this);
    卡片.setOrientation(LinearLayout.VERTICAL);
    卡片.setPadding(转像素(10), 转像素(8), 转像素(10), 转像素(8));
    卡片.setBackground(创建圆角背景(颜色_状态栏条, 颜色_卡片边框, 12, 1));

    // 第 1 行：模式端口徽章 + 实时战绩统计
    LinearLayout 顶信息行 = new LinearLayout(this);
    顶信息行.setOrientation(LinearLayout.HORIZONTAL);
    顶信息行.setGravity(Gravity.CENTER_VERTICAL);

    端口徽章文本 = new TextView(this);
    端口徽章文本.setTextColor(颜色_主文字);
    端口徽章文本.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
    端口徽章文本.setTypeface(Typeface.DEFAULT_BOLD);
    端口徽章文本.setPadding(转像素(8), 转像素(2), 转像素(8), 转像素(2));
    端口徽章文本.setBackground(创建圆角背景(颜色_辅按钮, 颜色_霓虹主紫, 8, 1));
    顶信息行.addView(端口徽章文本);

    战绩统计文本 = new TextView(this);
    战绩统计文本.setTextColor(颜色_副文字);
    战绩统计文本.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
    战绩统计文本.setGravity(Gravity.END);
    战绩统计文本.setSingleLine(true);
    战绩统计文本.setEllipsize(TextUtils.TruncateAt.END);
    LinearLayout.LayoutParams 统计参数 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
    统计参数.leftMargin = 转像素(8);
    顶信息行.addView(战绩统计文本, 统计参数);
    卡片.addView(顶信息行);

    // 第 2 行：5 阶段炫酷胶囊指示条
    LinearLayout 阶段行 = new LinearLayout(this);
    阶段行.setOrientation(LinearLayout.HORIZONTAL);
    阶段行.setGravity(Gravity.CENTER_VERTICAL);

    String[] 阶段标签文案 = {"①入口", "②登录", "③寻路", "④打分", "⑤通关"};
    阶段胶囊列表 = new TextView[阶段标签文案.length];
    for (int 序号 = 0; 序号 < 阶段标签文案.length; 序号++) {
      TextView 胶囊 = new TextView(this);
      胶囊.setText(阶段标签文案[序号]);
      胶囊.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
      胶囊.setGravity(Gravity.CENTER);
      胶囊.setPadding(转像素(4), 转像素(3), 转像素(4), 转像素(3));
      胶囊.setSingleLine(true);
      LinearLayout.LayoutParams 胶囊参数 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
      if (序号 > 0) {
        胶囊参数.leftMargin = 转像素(4);
      }
      阶段胶囊列表[序号] = 胶囊;
      阶段行.addView(胶囊, 胶囊参数);
    }
    卡片.addView(阶段行, 创建顶部间距参数(6));

    // 第 3 行：霓虹紫圆角水平进度条
    通关进度条 = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
    通关进度条.setMax(100);
    通关进度条.setProgress(0);
    通关进度条.setProgressDrawable(构建霓虹进度条绘制物());
    LinearLayout.LayoutParams 进度参数 = new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        转像素(6)
    );
    进度参数.topMargin = 转像素(6);
    卡片.addView(通关进度条, 进度参数);

    // 第 4 行：实时播报文案
    播报状态文本 = new TextView(this);
    播报状态文本.setTextColor(颜色_副文字);
    播报状态文本.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.2f);
    播报状态文本.setLineSpacing(转像素(2), 1.0f);
    卡片.addView(播报状态文本, 创建顶部间距参数(6));

    外框.addView(卡片);
    return 外框;
  }


  private Drawable 构建霓虹进度条绘制物() {
    GradientDrawable 轨道 = 创建圆角背景(颜色_未激活胶囊, 0, 4, 0);
    GradientDrawable 进度渐变 = new GradientDrawable(
        GradientDrawable.Orientation.LEFT_RIGHT,
        new int[]{颜色_霓虹主紫, 颜色_霓虹高光, 颜色_翡翠绿}
    );
    进度渐变.setCornerRadius(转像素(4));
    ClipDrawable 进度裁剪 = new ClipDrawable(进度渐变, Gravity.START, ClipDrawable.HORIZONTAL);
    LayerDrawable 组合层 = new LayerDrawable(new Drawable[]{轨道, 进度裁剪});
    组合层.setId(0, android.R.id.background);
    组合层.setId(1, android.R.id.progress);
    return 组合层;
  }


  private View 构建悬浮急刹条() {
    // 当控制面板收起且全自动运行中时亮出，确保拉满网页视野的同时随时能一秒急刹
    悬浮急刹条容器 = new LinearLayout(this);
    悬浮急刹条容器.setBackgroundColor(颜色_顶栏底色);
    悬浮急刹条容器.setPadding(转像素(10), 0, 转像素(10), 转像素(8));
    悬浮急刹条容器.setVisibility(View.GONE);

    Button 急刹按钮 = 创建圆角按钮("⏹ 紧急停止全自动", 颜色_警示红, 颜色_警示红按下, 13, 36);
    急刹按钮.setTypeface(Typeface.DEFAULT_BOLD);
    急刹按钮.setOnClickListener(视图 -> 手动紧急停止());
    悬浮急刹条容器.addView(急刹按钮, new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        转像素(36)
    ));
    return 悬浮急刹条容器;
  }


  private ScrollView 构建可折叠控制面板() {
    ScrollView 滚动壳 = new ScrollView(this);
    滚动壳.setBackgroundColor(颜色_页面底色);
    滚动壳.setFillViewport(false);
    滚动壳.setLayoutParams(new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT
    ));

    LinearLayout 外边距 = new LinearLayout(this);
    外边距.setOrientation(LinearLayout.VERTICAL);
    外边距.setPadding(转像素(10), 转像素(6), 转像素(10), 转像素(8));

    LinearLayout 卡片 = new LinearLayout(this);
    卡片.setOrientation(LinearLayout.VERTICAL);
    卡片.setPadding(转像素(12), 转像素(10), 转像素(12), 转像素(10));
    卡片.setBackground(创建圆角背景(颜色_卡片底色, 颜色_卡片边框, 14, 1));

    // 1. 顶部双模式切换栏（直观标出 6062 / 6063 防呆端口标识）
    LinearLayout 模式切换栏 = new LinearLayout(this);
    模式切换栏.setOrientation(LinearLayout.HORIZONTAL);
    模式切换栏.setPadding(转像素(4), 转像素(4), 转像素(4), 转像素(4));
    模式切换栏.setBackground(创建圆角背景(颜色_深层面板, 颜色_卡片边框, 12, 1));

    老师评教标签 = 创建场景标签按钮("🎓 给老师评教 · 6062");
    老师评教标签.setOnClickListener(视图 -> 切换业务场景(本地配置仓库.场景_老师评教, true));
    模式切换栏.addView(老师评教标签, new LinearLayout.LayoutParams(0, 转像素(40), 1.0f));

    辅导员打分标签 = 创建场景标签按钮("🧑‍🏫 给辅导员打分 · 6063");
    辅导员打分标签.setOnClickListener(视图 -> 切换业务场景(本地配置仓库.场景_辅导员打分, true));
    LinearLayout.LayoutParams 右标签参数 = new LinearLayout.LayoutParams(0, 转像素(40), 1.0f);
    右标签参数.leftMargin = 转像素(6);
    模式切换栏.addView(辅导员打分标签, 右标签参数);
    卡片.addView(模式切换栏);

    // 2. 简洁学号 + 密码输入行
    LinearLayout 账密行 = new LinearLayout(this);
    账密行.setOrientation(LinearLayout.HORIZONTAL);
    账密行.setGravity(Gravity.CENTER_VERTICAL);

    学号输入框 = 创建输入框("输入学号", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
    账密行.addView(学号输入框, new LinearLayout.LayoutParams(0, 转像素(42), 1.0f));

    密码输入框 = 创建输入框("输入密码", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
    LinearLayout.LayoutParams 密码参数 = new LinearLayout.LayoutParams(0, 转像素(42), 1.0f);
    密码参数.leftMargin = 转像素(8);
    账密行.addView(密码输入框, 密码参数);

    密码显隐按钮 = 创建圆角按钮("显", 颜色_辅按钮, 颜色_辅按钮按下, 12, 42);
    密码显隐按钮.setOnClickListener(视图 -> 切换密码可见状态());
    账密行.addView(密码显隐按钮, 创建横向间距参数(转像素(44), 转像素(42), 6, 0));
    卡片.addView(账密行, 创建顶部间距参数(9));

    // 3. 记住账密 + 好评语快捷预览行
    LinearLayout 快捷信息行 = new LinearLayout(this);
    快捷信息行.setOrientation(LinearLayout.HORIZONTAL);
    快捷信息行.setGravity(Gravity.CENTER_VERTICAL);

    记住账密勾选框 = 创建勾选框("记住账密(仅本机)");
    记住账密勾选框.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
    记住账密勾选框.setOnCheckedChangeListener((按钮, 已勾选) -> {
      if (正在初始化界面) {
        return;
      }
      if (!已勾选) {
        配置仓库.清除本机账密();
        提示短消息("已清除本机保存的学号密码");
      } else {
        保存当前表单配置();
      }
    });
    快捷信息行.addView(记住账密勾选框);

    好评预览快捷文本 = new TextView(this);
    好评预览快捷文本.setTextColor(颜色_提示文字);
    好评预览快捷文本.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
    好评预览快捷文本.setSingleLine(true);
    好评预览快捷文本.setEllipsize(TextUtils.TruncateAt.END);
    好评预览快捷文本.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
    好评预览快捷文本.setOnClickListener(视图 -> {
      切换高级抽屉展开状态(true);
      好评语输入框.requestFocus();
    });
    LinearLayout.LayoutParams 预览参数 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
    预览参数.leftMargin = 转像素(8);
    快捷信息行.addView(好评预览快捷文本, 预览参数);
    卡片.addView(快捷信息行, 创建顶部间距参数(4));

    // 4. 醒目 C 位主按钮：空闲为「⚡ 一键全自动通关」，运行中秒变「⏹ 紧急停止」
    主全自动按钮 = 创建霓虹主按钮("⚡ 一键全自动通关");
    主全自动按钮.setOnClickListener(视图 -> {
      if (全自动运行中) {
        手动紧急停止();
      } else {
        点击一键全自动通关();
      }
    });
    LinearLayout.LayoutParams 主钮参数 = new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        转像素(50)
    );
    主钮参数.topMargin = 转像素(8);
    卡片.addView(主全自动按钮, 主钮参数);

    // 5. 默认折叠的「🛠 高级设置与分步手动」抽屉
    高级抽屉切换按钮 = 创建圆角按钮("🛠 高级设置与分步手动 ▸", 颜色_深层面板, 颜色_辅按钮, 12.2f, 36);
    高级抽屉切换按钮.setTextColor(颜色_副文字);
    高级抽屉切换按钮.setOnClickListener(视图 -> 切换高级抽屉展开状态(!高级抽屉已展开));
    LinearLayout.LayoutParams 抽屉钮参数 = new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        转像素(36)
    );
    抽屉钮参数.topMargin = 转像素(8);
    卡片.addView(高级抽屉切换按钮, 抽屉钮参数);

    高级抽屉容器 = 构建高级设置抽屉();
    卡片.addView(高级抽屉容器);

    外边距.addView(卡片);
    滚动壳.addView(外边距);
    return 滚动壳;
  }


  private LinearLayout 构建高级设置抽屉() {
    LinearLayout 容器 = new LinearLayout(this);
    容器.setOrientation(LinearLayout.VERTICAL);
    容器.setPadding(转像素(10), 转像素(10), 转像素(10), 转像素(10));
    容器.setBackground(创建圆角背景(颜色_深层面板, 颜色_卡片边框, 12, 1));
    容器.setVisibility(View.GONE);
    容器.setLayoutParams(创建顶部间距参数(8));

    // 分步手动兜底三钮
    容器.addView(创建小节标签("分步手动兜底（想自己掌控节奏时随时单步点）"));
    LinearLayout 分步行 = new LinearLayout(this);
    分步行.setOrientation(LinearLayout.HORIZONTAL);

    Button 仅登录按钮 = 创建圆角按钮("🔑 仅登录", 颜色_辅按钮, 颜色_辅按钮按下, 12, 38);
    仅登录按钮.setOnClickListener(视图 -> 点击手动仅登录());
    分步行.addView(仅登录按钮, new LinearLayout.LayoutParams(0, 转像素(38), 1.0f));

    Button 仅去目标页按钮 = 创建圆角按钮("🧭 仅去目标页", 颜色_辅按钮, 颜色_辅按钮按下, 12, 38);
    仅去目标页按钮.setOnClickListener(视图 -> 点击手动仅去目标页());
    LinearLayout.LayoutParams 步二参数 = new LinearLayout.LayoutParams(0, 转像素(38), 1.05f);
    步二参数.leftMargin = 转像素(6);
    分步行.addView(仅去目标页按钮, 步二参数);

    Button 仅填当前页按钮 = 创建圆角按钮("✨ 仅填当前页", 颜色_翡翠绿, 颜色_翡翠绿按下, 12, 38);
    仅填当前页按钮.setTypeface(Typeface.DEFAULT_BOLD);
    仅填当前页按钮.setOnClickListener(视图 -> 点击手动仅填当前页());
    LinearLayout.LayoutParams 步三参数 = new LinearLayout.LayoutParams(0, 转像素(38), 1.05f);
    步三参数.leftMargin = 转像素(6);
    分步行.addView(仅填当前页按钮, 步三参数);
    容器.addView(分步行, 创建顶部间距参数(5));

    // 本模式专属入口网址
    网址小节标题 = 创建小节标签("本模式专属入口网址");
    容器.addView(网址小节标题, 创建顶部间距参数(10));

    LinearLayout 网址行 = new LinearLayout(this);
    网址行.setOrientation(LinearLayout.HORIZONTAL);
    网址行.setGravity(Gravity.CENTER_VERTICAL);

    网址输入框 = 创建输入框("学校入口网址", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
    网址行.addView(网址输入框, new LinearLayout.LayoutParams(0, 转像素(40), 1.0f));

    Button 恢复默认按钮 = 创建圆角按钮("恢复默认", 颜色_辅按钮, 颜色_辅按钮按下, 11.5f, 40);
    恢复默认按钮.setOnClickListener(视图 -> {
      中止当前流程(null, 0, 0);
      String 默认址 = 配置仓库.恢复场景默认网址(当前场景);
      网址输入框.setText(默认址);
      保存当前表单配置();
      刷新场景界面外观();
      加载主窗口网址(默认址);
      更新播报文案("🌐 已恢复并打开本模式默认入口：" + 默认址);
      提示短消息("已恢复本模式默认入口");
    });
    网址行.addView(恢复默认按钮, 创建横向间距参数(ViewGroup.LayoutParams.WRAP_CONTENT, 转像素(40), 6, 0));

    Button 打开网址按钮 = 创建圆角按钮("打开", 颜色_辅按钮, 颜色_辅按钮按下, 11.5f, 40);
    打开网址按钮.setOnClickListener(视图 -> {
      中止当前流程(null, 0, 0);
      String 新网址 = 本地配置仓库.规范化场景网址(读取输入文本(网址输入框), 当前场景);
      网址输入框.setText(新网址);
      保存当前表单配置();
      刷新场景界面外观();
      加载主窗口网址(新网址);
      更新播报文案("🌐 正在打开本模式入口：" + 新网址);
    });
    网址行.addView(打开网址按钮, 创建横向间距参数(ViewGroup.LayoutParams.WRAP_CONTENT, 转像素(40), 6, 0));
    容器.addView(网址行, 创建顶部间距参数(4));

    // 本模式好评语
    容器.addView(创建小节标签("本模式预填好评语（只填空白评语框，不覆盖手写内容）"), 创建顶部间距参数(10));
    好评语输入框 = 创建输入框("输入想自动填的好评语", InputType.TYPE_CLASS_TEXT);
    好评语输入框.setOnFocusChangeListener((视图, 获焦) -> {
      if (!获焦 && !正在初始化界面) {
        保存当前表单配置();
        刷新好评语预览();
      }
    });
    LinearLayout.LayoutParams 评语参数 = new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        转像素(40)
    );
    评语参数.topMargin = 转像素(4);
    容器.addView(好评语输入框, 评语参数);

    // 核心开关组
    自动提交勾选框 = 创建勾选框("填完自动保存 / 提交");
    自动提交勾选框.setOnCheckedChangeListener((按钮, 已勾选) -> {
      if (!正在初始化界面) {
        保存当前表单配置();
      }
    });
    容器.addView(自动提交勾选框, 创建顶部间距参数(8));
    容器.addView(创建开关说明文字("默认开启，点一下主按钮即可全自动交卷；想先人工核对可关掉"));

    自动连评勾选框 = 创建勾选框("自动连评全部未评项");
    自动连评勾选框.setOnCheckedChangeListener((按钮, 已勾选) -> {
      if (!正在初始化界面) {
        保存当前表单配置();
      }
    });
    容器.addView(自动连评勾选框, 创建顶部间距参数(6));
    容器.addView(创建开关说明文字("默认开启，评完一门自动切下一门直到列表稳定清空"));

    防全选一样勾选框 = 创建勾选框("防“全选一样”末题微调（最后 1 题略降半档）");
    防全选一样勾选框.setOnCheckedChangeListener((按钮, 已勾选) -> {
      if (!正在初始化界面) {
        保存当前表单配置();
      }
    });
    容器.addView(防全选一样勾选框, 创建顶部间距参数(6));
    容器.addView(创建开关说明文字("全自动若撞上“不能全选一样”提示也会自动微调重试 1 次"));

    // 底部脱敏诊断复制与安全承诺
    LinearLayout 排障行 = new LinearLayout(this);
    排障行.setOrientation(LinearLayout.HORIZONTAL);
    排障行.setGravity(Gravity.CENTER_VERTICAL);

    Button 诊断按钮 = 创建圆角按钮("📋 复制脱敏页面诊断", 颜色_辅按钮, 颜色_辅按钮按下, 11.5f, 36);
    诊断按钮.setTextColor(颜色_副文字);
    诊断按钮.setOnClickListener(视图 -> 复制脱敏反馈信息());
    排障行.addView(诊断按钮, new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.WRAP_CONTENT,
        转像素(36)
    ));

    TextView 安心标签 = new TextView(this);
    安心标签.setText("遇验证码自动停手 · 零隐私上传");
    安心标签.setTextColor(颜色_提示文字);
    安心标签.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
    安心标签.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
    LinearLayout.LayoutParams 安心参数 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
    安心参数.leftMargin = 转像素(6);
    排障行.addView(安心标签, 安心参数);
    容器.addView(排障行, 创建顶部间距参数(10));

    return 容器;
  }


  private void 回填本地配置() {
    正在初始化界面 = true;
    当前场景 = 配置仓库.读取当前场景();
    网址输入框.setText(配置仓库.读取场景入口网址(当前场景));
    记住账密勾选框.setChecked(配置仓库.读取是否记住账密());
    学号输入框.setText(配置仓库.读取学号());
    密码输入框.setText(配置仓库.读取密码());
    自动提交勾选框.setChecked(配置仓库.读取是否自动提交());
    自动连评勾选框.setChecked(配置仓库.读取是否自动连评());
    防全选一样勾选框.setChecked(配置仓库.读取是否防全选一样());
    好评语输入框.setText(配置仓库.读取场景评语(当前场景));
    刷新场景界面外观();
    正在初始化界面 = false;
  }


  private void 保存当前表单配置() {
    配置仓库.保存全部配置(
        当前场景,
        读取输入文本(网址输入框),
        记住账密勾选框.isChecked(),
        读取输入文本(学号输入框),
        读取输入文本(密码输入框),
        自动提交勾选框.isChecked(),
        防全选一样勾选框.isChecked(),
        自动连评勾选框.isChecked(),
        读取输入文本(好评语输入框)
    );
  }


  private void 切换业务场景(String 新场景, boolean 用户主动切换) {
    String 规范新场景 = 全自动规则引擎.规范化场景(新场景);
    if (规范新场景.equals(当前场景)) {
      return;
    }

    保存当前表单配置();
    中止当前流程(null, 0, 0);

    当前场景 = 规范新场景;
    配置仓库.保存当前场景(当前场景);

    String 新入口网址 = 配置仓库.读取场景入口网址(当前场景);
    正在初始化界面 = true;
    网址输入框.setText(新入口网址);
    好评语输入框.setText(配置仓库.读取场景评语(当前场景));
    正在初始化界面 = false;
    刷新场景界面外观();

    if (用户主动切换) {
      WebView 活动页 = 获取当前活动网页();
      String 当前网址 = 活动页 != null ? 活动页.getUrl() : "";
      if (!全自动规则引擎.网址主机端口匹配(当前网址, 新入口网址) || 存在弹出子窗()) {
        String 端口标识 = 全自动规则引擎.提取端口短标识(新入口网址, 当前场景);
        String 场景名 = 获取场景中文名(当前场景);
        更新实时看板(1, 10, "🔀 已切换至【" + 场景名 + "】，正自动打开 " + 端口标识 + " 专属入口...");
        加载主窗口网址(新入口网址);
      } else {
        更新空闲态看板();
      }
    }
  }


  private void 刷新场景界面外观() {
    boolean 是老师评教 = 本地配置仓库.场景_老师评教.equals(当前场景);
    String 评教端口 = 全自动规则引擎.提取端口短标识(
        配置仓库.读取场景入口网址(本地配置仓库.场景_老师评教),
        本地配置仓库.场景_老师评教
    );
    String 辅导员端口 = 全自动规则引擎.提取端口短标识(
        配置仓库.读取场景入口网址(本地配置仓库.场景_辅导员打分),
        本地配置仓库.场景_辅导员打分
    );

    老师评教标签.setText("🎓 给老师评教 · " + 评教端口);
    辅导员打分标签.setText("🧑‍🏫 给辅导员打分 · " + 辅导员端口);
    应用标签选中外观(老师评教标签, 是老师评教);
    应用标签选中外观(辅导员打分标签, !是老师评教);

    String 当前端口 = 是老师评教 ? 评教端口 : 辅导员端口;
    端口徽章文本.setText((是老师评教 ? "🎓 评教 · " : "🧑‍🏫 辅导员 · ") + 当前端口);
    网址小节标题.setText(
        是老师评教
            ? "给老师评教专属入口网址（默认 6062，与辅导员互不串线）"
            : "给辅导员打分专属入口网址（默认 6063，与评教互不串线）"
    );
    刷新好评语预览();
    刷新运行态按钮外观();
  }


  private void 刷新好评语预览() {
    if (好评预览快捷文本 == null) {
      return;
    }
    String 评语 = 读取输入文本(好评语输入框).trim();
    if (评语.isEmpty()) {
      评语 = 配置仓库.读取场景评语(当前场景);
    }
    好评预览快捷文本.setText("💬 好评语：" + 评语 + " ✎");
  }


  private void 应用标签选中外观(Button 标签按钮, boolean 已选中) {
    if (已选中) {
      标签按钮.setBackground(创建圆角背景(颜色_霓虹主紫, 颜色_标签边框亮, 9, 1));
      标签按钮.setTextColor(颜色_主文字);
      标签按钮.setTypeface(Typeface.DEFAULT_BOLD);
    } else {
      标签按钮.setBackground(创建圆角背景(Color.TRANSPARENT, 0, 9, 0));
      标签按钮.setTextColor(颜色_提示文字);
      标签按钮.setTypeface(Typeface.DEFAULT);
    }
  }


  private void 刷新运行态按钮外观() {
    if (主全自动按钮 != null) {
      if (全自动运行中) {
        主全自动按钮.setText("⏹ 紧急停止（全自动运行中...）");
        应用实心按钮背景(主全自动按钮, 颜色_警示红, 颜色_警示红按下, 12);
      } else {
        主全自动按钮.setText("⚡ 一键全自动通关");
        主全自动按钮.setBackground(构建霓虹主按钮背景());
      }
    }
    if (悬浮急刹条容器 != null) {
      boolean 显示悬浮急刹 = 全自动运行中 && !控制面板已展开;
      悬浮急刹条容器.setVisibility(显示悬浮急刹 ? View.VISIBLE : View.GONE);
    }
  }


  private void 更新空闲态看板() {
    String 端口 = 全自动规则引擎.提取端口短标识(配置仓库.读取场景入口网址(当前场景), 当前场景);
    String 场景名 = 获取场景中文名(当前场景);
    更新阶段胶囊与进度(0, 0);
    战绩统计文本.setText("就绪 · 端口 " + 端口);
    播报状态文本.setText("⚡ 填好学号密码，点下方「⚡ 一键全自动通关」，自动登录→寻路→打分→提交一气呵成（"
        + 场景名 + "）！");
  }


  private void 更新实时看板(int 阶段索引, int 进度值, String 播报文案) {
    更新阶段胶囊与进度(阶段索引, 进度值);
    刷新实时战绩文字();
    if (播报文案 != null) {
      播报状态文本.setText(播报文案);
    }
  }


  private void 更新播报文案(String 播报文案) {
    if (播报状态文本 != null && 播报文案 != null) {
      播报状态文本.setText(播报文案);
    }
  }


  private void 刷新实时战绩文字() {
    if (战绩统计文本 == null) {
      return;
    }
    int 已完成 = 熔断器.获取已完成门数();
    if (全自动启动时间戳 > 0L && (全自动运行中 || 已完成 > 0)) {
      String 耗时 = 全自动规则引擎.格式化耗时文案(SystemClock.elapsedRealtime() - 全自动启动时间戳);
      if (已完成 > 0) {
        战绩统计文本.setText("已完成 " + 已完成 + " 项 · " + 耗时);
      } else {
        战绩统计文本.setText("运行中 · " + 耗时);
      }
    } else {
      String 端口 = 全自动规则引擎.提取端口短标识(配置仓库.读取场景入口网址(当前场景), 当前场景);
      战绩统计文本.setText("就绪 · 端口 " + 端口);
    }
  }


  private void 更新阶段胶囊与进度(int 当前阶段号, int 进度百分比) {
    if (通关进度条 != null) {
      通关进度条.setProgress(Math.max(0, Math.min(100, 进度百分比)));
    }
    if (阶段胶囊列表 == null) {
      return;
    }
    for (int 索引 = 0; 索引 < 阶段胶囊列表.length; 索引++) {
      int 胶囊号 = 索引 + 1;
      TextView 胶囊 = 阶段胶囊列表[索引];
      if (当前阶段号 == 5) {
        胶囊.setBackground(创建圆角背景(颜色_翡翠绿, 0, 7, 0));
        胶囊.setTextColor(颜色_主文字);
        胶囊.setTypeface(Typeface.DEFAULT_BOLD);
      } else if (当前阶段号 > 0 && 胶囊号 < 当前阶段号) {
        胶囊.setBackground(创建圆角背景(颜色_翡翠绿按下, 0, 7, 0));
        胶囊.setTextColor(颜色_主文字);
        胶囊.setTypeface(Typeface.DEFAULT);
      } else if (当前阶段号 > 0 && 胶囊号 == 当前阶段号) {
        胶囊.setBackground(创建圆角背景(颜色_霓虹主紫, 颜色_标签边框亮, 7, 1));
        胶囊.setTextColor(颜色_主文字);
        胶囊.setTypeface(Typeface.DEFAULT_BOLD);
      } else {
        胶囊.setBackground(创建圆角背景(颜色_未激活胶囊, 0, 7, 0));
        胶囊.setTextColor(颜色_提示文字);
        胶囊.setTypeface(Typeface.DEFAULT);
      }
    }
  }


  // ==================== 多窗 WebView 栈管理（支持 window.open / window.close） ====================

  private void 初始化主网页视图() {
    WebView 主页视图 = 创建并配置网页视图();
    网页视图栈.add(主页视图);
    网页栈容器.addView(主页视图, new FrameLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.MATCH_PARENT
    ));
  }


  private WebView 获取当前活动网页() {
    if (网页视图栈.isEmpty()) {
      return null;
    }
    return 网页视图栈.get(网页视图栈.size() - 1);
  }


  private WebView 获取主网页() {
    if (网页视图栈.isEmpty()) {
      return null;
    }
    return 网页视图栈.get(0);
  }


  private boolean 存在弹出子窗() {
    return 网页视图栈.size() > 1;
  }


  private void 加载主窗口网址(String 网址) {
    清理全部弹出子窗();
    WebView 主窗 = 获取主网页();
    if (主窗 != null) {
      主窗.loadUrl(网址);
    }
  }


  private boolean 执行网页后退或关闭子窗() {
    WebView 活动页 = 获取当前活动网页();
    if (活动页 == null) {
      return false;
    }
    if (活动页.canGoBack()) {
      活动页.goBack();
      return true;
    }
    if (存在弹出子窗()) {
      关闭并销毁弹出子窗(活动页);
      return true;
    }
    return false;
  }


  private void 关闭并销毁弹出子窗(WebView 目标子窗) {
    int 索引 = 网页视图栈.indexOf(目标子窗);
    if (索引 <= 0) {
      return;
    }
    if (目标子窗 == 当前在飞网页视图) {
      // 子窗销毁会吞掉尚未返回的 evaluateJavascript 回调，必须立刻解开单飞锁避免后续寻路死锁
      取消在飞看门狗();
      当前在飞网页视图 = null;
      单飞协调器.强制释放当前在飞调用(单飞协调器.获取当前运行号());
    }
    网页视图栈.remove(索引);
    if (网页栈容器 != null) {
      网页栈容器.removeView(目标子窗);
    }
    安全释放单个网页视图(目标子窗);
  }


  private void 清理全部弹出子窗() {
    while (网页视图栈.size() > 1) {
      WebView 顶层子窗 = 网页视图栈.get(网页视图栈.size() - 1);
      关闭并销毁弹出子窗(顶层子窗);
    }
  }


  private void 销毁全部网页视图() {
    取消在飞看门狗();
    当前在飞网页视图 = null;
    单飞协调器.停止当前运行();
    for (int 索引 = 网页视图栈.size() - 1; 索引 >= 0; 索引--) {
      WebView 视图 = 网页视图栈.get(索引);
      if (网页栈容器 != null) {
        网页栈容器.removeView(视图);
      }
      安全释放单个网页视图(视图);
    }
    网页视图栈.clear();
  }


  private void 安全释放单个网页视图(WebView 视图) {
    if (视图 == null) {
      return;
    }
    视图.stopLoading();
    视图.setWebChromeClient(null);
    视图.setWebViewClient(new WebViewClient());
    视图.destroy();
  }


  private WebView 创建并配置网页视图() {
    WebView 视图 = new WebView(this);
    视图.setBackgroundColor(Color.WHITE);

    WebSettings 网页设置 = 视图.getSettings();
    网页设置.setJavaScriptEnabled(true);
    网页设置.setDomStorageEnabled(true);
    网页设置.setDatabaseEnabled(true);
    // 完整接管青果 window.open / target="_blank" 弹窗，保留 window.opener 与 window.close 语义
    网页设置.setSupportMultipleWindows(true);
    网页设置.setJavaScriptCanOpenWindowsAutomatically(true);
    网页设置.setUseWideViewPort(true);
    网页设置.setLoadWithOverviewMode(true);
    网页设置.setSupportZoom(true);
    网页设置.setBuiltInZoomControls(true);
    网页设置.setDisplayZoomControls(false);
    网页设置.setUserAgentString(桌面浏览器标识);

    CookieManager 饼干管理 = CookieManager.getInstance();
    饼干管理.setAcceptCookie(true);
    饼干管理.setAcceptThirdPartyCookies(视图, true);

    视图.setWebViewClient(new WebViewClient() {
      @Override
      public boolean shouldOverrideUrlLoading(WebView 源视图, WebResourceRequest 请求) {
        return false;
      }

      @Override
      public void onPageFinished(WebView 源视图, String 网址) {
        super.onPageFinished(源视图, 网址);
        // 只响应当前栈顶活动窗口，且经唯一主任务槽防抖唤醒（绝不绕过单飞锁并发双发）
        if (源视图 != 获取当前活动网页() || 单飞协调器.是否调用进行中()) {
          return;
        }
        final long 捕获运行号 = 单飞协调器.获取当前运行号();
        if (当前阶段 == 流程阶段.全自动_核对入口) {
          预约唯一主任务(() -> 执行全自动登录探测(捕获运行号), 420L);
        } else if (当前阶段 == 流程阶段.全自动_等待登录结果) {
          预约唯一主任务(() -> 检查全自动登录结果(捕获运行号), 480L);
        } else if (当前阶段 == 流程阶段.手动_等待登录页) {
          预约唯一主任务(() -> 执行手动自动登录(捕获运行号), 400L);
        } else if (当前阶段 == 流程阶段.手动_等待登录跳转) {
          预约唯一主任务(() -> 检查手动登录跳转(捕获运行号), 520L);
        }
      }

      @Override
      public void onReceivedError(
          WebView 源视图,
          WebResourceRequest 请求,
          WebResourceError 错误
      ) {
        super.onReceivedError(源视图, 请求, 错误);
        if (源视图 == 获取当前活动网页()
            && 请求 != null
            && 请求.isForMainFrame()
            && 当前阶段 != 流程阶段.空闲) {
          CharSequence 错误说明 = 错误 != null ? 错误.getDescription() : "网络连接失败";
          中止当前流程(
              "⚠️ 网页打不开（" + 错误说明 + "），检查一下校园网或点右上角「刷新」再试～",
              0,
              0
          );
        }
      }
    });

    视图.setWebChromeClient(new WebChromeClient() {
      @Override
      public boolean onCreateWindow(
          WebView 源视图,
          boolean 是弹窗,
          boolean 用户手势,
          Message 结果消息
      ) {
        if (isFinishing()
            || isDestroyed()
            || 结果消息 == null
            || !(结果消息.obj instanceof WebView.WebViewTransport)) {
          return false;
        }
        // 控制弹窗栈深上限，避免异常网站无限弹窗耗尽内存
        while (网页视图栈.size() >= 最大网页栈深度) {
          关闭并销毁弹出子窗(网页视图栈.get(1));
        }
        WebView 新子窗 = 创建并配置网页视图();
        网页视图栈.add(新子窗);
        网页栈容器.addView(新子窗, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        ));

        WebView.WebViewTransport 移交容器 = (WebView.WebViewTransport) 结果消息.obj;
        移交容器.setWebView(新子窗);
        结果消息.sendToTarget();

        if (全自动运行中) {
          更新播报文案("🪟 已打开新评教窗口，正在等待打分表加载...");
        }
        return true;
      }

      @Override
      public void onCloseWindow(WebView 待关闭窗) {
        super.onCloseWindow(待关闭窗);
        boolean 确实是弹出子窗 = 网页视图栈.indexOf(待关闭窗) > 0;
        boolean 吞掉了在飞调用 = 待关闭窗 != null && 待关闭窗 == 当前在飞网页视图;
        关闭并销毁弹出子窗(待关闭窗);

        if (!确实是弹出子窗 || !全自动运行中) {
          return;
        }
        final long 捕获运行号 = 单飞协调器.获取当前运行号();
        // 子窗主动 window.close() 是青果评教提交完成的强信号；
        // 同时兼容同步提交后直接关窗（尚未收到回调、阶段仍在全自动_填表提交）
        if (当前阶段 == 流程阶段.全自动_等待提交回执
            || (当前阶段 == 流程阶段.全自动_填表提交
                && 吞掉了在飞调用
                && 自动提交勾选框.isChecked()
                && 待执行主任务 == null)) {
          处理全自动提交成功回执(捕获运行号, "评教子窗口已自动关闭");
        } else if (吞掉了在飞调用 && 待执行主任务 == null && 当前阶段 != 流程阶段.空闲) {
          // 其余阶段子窗意外自关吞掉回调且已取消看门狗时，立刻唤醒恢复防静默停摆
          处理在飞回调丢失恢复(捕获运行号);
        }
      }

      @Override
      public boolean onJsAlert(WebView 源视图, String 网址, String 消息, JsResult 结果) {
        if (isFinishing() || isDestroyed()) {
          结果.cancel();
          return true;
        }
        if (全自动运行中) {
          return 接管全自动网页弹窗(false, 消息, 结果);
        }
        弹出原生提示窗("学校网页提示", 消息, 结果);
        return true;
      }

      @Override
      public boolean onJsConfirm(WebView 源视图, String 网址, String 消息, JsResult 结果) {
        if (isFinishing() || isDestroyed()) {
          结果.cancel();
          return true;
        }
        if (全自动运行中) {
          return 接管全自动网页弹窗(true, 消息, 结果);
        }
        弹出原生确认窗("学校网页确认", 消息, 结果);
        return true;
      }

      @Override
      public boolean onJsPrompt(
          WebView 源视图,
          String 网址,
          String 消息,
          String 默认值,
          JsPromptResult 结果
      ) {
        if (isFinishing() || isDestroyed()) {
          结果.cancel();
          return true;
        }
        if (全自动运行中) {
          中止当前流程("⏸ 学校网页弹出了手动输入框，已暂停全自动交给你处理～", 0, 0);
        }
        EditText 弹窗输入框 = new EditText(主界面.this);
        弹窗输入框.setText(默认值 == null ? "" : 默认值);
        new AlertDialog.Builder(主界面.this)
            .setTitle("学校网页输入")
            .setMessage(消息)
            .setView(弹窗输入框)
            .setPositiveButton("确定", (弹窗, 按钮) -> 结果.confirm(弹窗输入框.getText().toString()))
            .setNegativeButton("取消", (弹窗, 按钮) -> 结果.cancel())
            .setOnCancelListener(弹窗 -> 结果.cancel())
            .show();
        return true;
      }
    });

    return 视图;
  }


  /**
   * 全自动模式专属弹窗接管：严守 onJsConfirm 遇警告/报错必调 cancel()，绝不强行提交。
   */
  private boolean 接管全自动网页弹窗(boolean 是确认框, String 消息, JsResult 结果) {
    String 清洁消息 = 消息 == null ? "" : 消息.trim();
    全自动规则引擎.弹窗判定结果 判定 = 全自动规则引擎.判定全自动弹窗策略(
        是确认框,
        清洁消息,
        熔断器.当前可自愈()
    );

    if (判定.动作 == 全自动规则引擎.弹窗动作.交由人工弹窗) {
      中止当前流程("⏸ 遇到需你亲自拍板的网页确认弹窗，已暂停全自动：" + 清洁消息, 0, 0);
      if (是确认框) {
        弹出原生确认窗("学校网页确认（已暂停全自动）", 清洁消息, 结果);
      } else {
        弹出原生提示窗("学校网页提示（已暂停全自动）", 清洁消息, 结果);
      }
      return true;
    }

    // 关键合规保护：确认框命中错误/全选一样时必须 cancel()，仅正向提交与 alert 才 confirm()
    if (是确认框 && 判定.确认框应取消) {
      结果.cancel();
    } else {
      结果.confirm();
    }

    final long 捕获运行号 = 单飞协调器.获取当前运行号();

    if (判定.动作 == 全自动规则引擎.弹窗动作.自动确认并继续) {
      更新播报文案("💬 已自动确认学校弹窗：" + 截断短文(清洁消息, 32));
      return true;
    }

    if (判定.动作 == 全自动规则引擎.弹窗动作.自动确认并推进完成) {
      本门已获明确成功回执 = true;
      处理全自动提交成功回执(捕获运行号, 清洁消息);
      return true;
    }

    if (判定.动作 == 全自动规则引擎.弹窗动作.自动确认并微调重试) {
      if (熔断器.申请全选一样自愈()) {
        本门强制防同档微调 = true;
        当前提交轮次++;
        当前阶段 = 流程阶段.全自动_填表提交;
        刷新步骤截止时间();
        更新实时看板(4, 72, "🛡️ 检测到“不能全选一样”，自动微调最后 1 题重试中...");
        预约唯一主任务(() -> 执行全自动填表与提交(捕获运行号), 700L);
      } else {
        中止当前流程("⚠️ 已尝试微调最后 1 题仍被学校拦截：" + 清洁消息, 4, 75);
      }
      return true;
    }

    // 自动关闭并停止报错：把学校网页的真实错误原因清清楚楚呈给用户
    中止当前流程("⚠️ 学校网页提示：" + (清洁消息.isEmpty() ? 判定.原因说明 : 清洁消息), 0, 0);
    return true;
  }


  private void 弹出原生提示窗(String 标题, String 消息, JsResult 结果) {
    new AlertDialog.Builder(this)
        .setTitle(标题)
        .setMessage(消息)
        .setPositiveButton("知道了", (弹窗, 按钮) -> 结果.confirm())
        .setOnCancelListener(弹窗 -> 结果.cancel())
        .show();
  }


  private void 弹出原生确认窗(String 标题, String 消息, JsResult 结果) {
    new AlertDialog.Builder(this)
        .setTitle(标题)
        .setMessage(消息)
        .setPositiveButton("确定", (弹窗, 按钮) -> 结果.confirm())
        .setNegativeButton("取消", (弹窗, 按钮) -> 结果.cancel())
        .setOnCancelListener(弹窗 -> 结果.cancel())
        .show();
  }


  // ==================== 一键全自动通关状态机（单飞锁 + 防假通关） ====================

  private void 点击一键全自动通关() {
    String 目标入口网址 = 本地配置仓库.规范化场景网址(读取输入文本(网址输入框), 当前场景);
    网址输入框.setText(目标入口网址);
    保存当前表单配置();
    刷新场景界面外观();
    切换高级抽屉展开状态(false);

    final long 新运行号 = 开始全自动流程();
    String 端口 = 全自动规则引擎.提取端口短标识(目标入口网址, 当前场景);
    WebView 活动页 = 获取当前活动网页();
    String 当前网址 = 活动页 != null ? 活动页.getUrl() : "";

    if (活动页 != null && 全自动规则引擎.网址主机端口匹配(当前网址, 目标入口网址)) {
      更新实时看板(1, 18, "✅ 已在 " + 端口 + " 正确入口，正在检测登录状态...");
      当前阶段 = 流程阶段.全自动_尝试登录;
      预约唯一主任务(() -> 执行全自动登录探测(新运行号), 180L);
    } else {
      更新实时看板(1, 12, "🌐 正在切换至 " + 端口 + " 专属入口并等待页面就绪...");
      加载主窗口网址(目标入口网址);
      // 兜底防老旧页面不派发 onPageFinished；若 onPageFinished 提前触发会通过唯一主任务槽覆盖本兜底
      预约唯一主任务(() -> {
        if (运行有效(新运行号) && 当前阶段 == 流程阶段.全自动_核对入口) {
          执行全自动登录探测(新运行号);
        }
      }, 2600L);
    }
  }


  private void 执行全自动登录探测(final long 运行号) {
    if (!运行有效(运行号) || !全自动运行中) {
      return;
    }
    if (当前阶段 != 流程阶段.全自动_核对入口 && 当前阶段 != 流程阶段.全自动_尝试登录) {
      return;
    }
    if (检查并处理步骤超时(运行号)) {
      return;
    }

    当前阶段 = 流程阶段.全自动_尝试登录;
    final String 学号 = 读取输入文本(学号输入框).trim();
    final String 密码 = 读取输入文本(密码输入框);

    单飞执行脚本(运行号, 考评脚本内核.生成登录结果检查脚本(), 原始值 -> {
      if (!运行有效(运行号) || !全自动运行中 || 当前阶段 != 流程阶段.全自动_尝试登录) {
        return;
      }
      JSONObject 探测结果 = 解析Js返回Json(原始值);
      if (探测结果 == null) {
        预约唯一主任务(() -> 执行全自动登录探测(运行号), 900L);
        return;
      }

      String 探测态 = 探测结果.optString("状态", "");
      if ("加载中".equals(探测态)) {
        预约唯一主任务(() -> 执行全自动登录探测(运行号), 600L);
        return;
      }

      if ("已登录".equals(探测态)) {
        熔断器.记录实质进展();
        更新实时看板(3, 45, "🟢 检测到已登录校园平台，自动跳过登录直奔目标页...");
        进入全自动寻路阶段(运行号, 220L, true);
        return;
      }

      if ("需要验证码".equals(探测态)) {
        String 验型 = 探测结果.optString("验证码类型", "验证码");
        中止当前流程(
            "🔐 检测到" + 验型 + "，请直接在下方网页手动输入并登录；登进去后再点「⚡ 一键全自动通关」即可秒接力通关！",
            2,
            25
        );
        return;
      }

      if (学号.isEmpty() || 密码.isEmpty()) {
        中止当前流程("😊 当前处于登录页，先填好学号和密码，再点「⚡ 一键全自动通关」哦！", 2, 20);
        提示短消息("请先输入学号和密码");
        return;
      }

      更新实时看板(2, 28, "🔑 正在自动填写学号密码并登录校园平台...");
      单飞执行脚本(运行号, 考评脚本内核.生成自动登录脚本(学号, 密码), 登录返回 -> {
        if (!运行有效(运行号) || !全自动运行中 || 当前阶段 != 流程阶段.全自动_尝试登录) {
          return;
        }
        JSONObject 登结果 = 解析Js返回Json(登录返回);
        if (登结果 == null) {
          预约唯一主任务(() -> 执行全自动登录探测(运行号), 900L);
          return;
        }

        String 状态 = 登结果.optString("状态", "");
        if ("非登录页".equals(状态)) {
          熔断器.记录实质进展();
          更新实时看板(3, 45, "🟢 已登录校园平台，正在寻路进入评价页...");
          进入全自动寻路阶段(运行号, 260L, true);
          return;
        }

        if ("需要验证码".equals(状态)) {
          String 验型 = 登结果.optString("验证码类型", "验证码");
          中止当前流程(
              "🔐 登录页出现了" + 验型 + "，请在下方网页亲自输完验证码再登录，登进去后点「⚡ 一键全自动通关」继续！",
              2,
              25
          );
          return;
        }

        if ("已提交".equals(状态) || "登录中".equals(状态)) {
          本轮全自动已登录过 = true;
          当前阶段 = 流程阶段.全自动_等待登录结果;
          登录提交时间戳 = SystemClock.elapsedRealtime();
          刷新步骤截止时间();
          更新实时看板(2, 36, "⏳ 登录请求已发出，等待校园平台跳转主页...");
          // 650ms 快检：抢在 6063 的 #msg 三秒清空前第一时间捕捉密码错或验证码激活
          预约唯一主任务(() -> 检查全自动登录结果(运行号), 650L);
          return;
        }

        预约唯一主任务(() -> 执行全自动登录探测(运行号), 900L);
      });
    });
  }


  private void 检查全自动登录结果(final long 运行号) {
    if (!运行有效(运行号) || !全自动运行中 || 当前阶段 != 流程阶段.全自动_等待登录结果) {
      return;
    }
    if (检查并处理步骤超时(运行号)) {
      return;
    }

    单飞执行脚本(运行号, 考评脚本内核.生成登录结果检查脚本(), 原始值 -> {
      if (!运行有效(运行号) || !全自动运行中 || 当前阶段 != 流程阶段.全自动_等待登录结果) {
        return;
      }
      JSONObject 结果 = 解析Js返回Json(原始值);
      if (结果 == null) {
        预约唯一主任务(() -> 检查全自动登录结果(运行号), 700L);
        return;
      }

      String 状态 = 结果.optString("状态", "");
      String 报错文案 = 结果.optString("报错文案", "");

      if ("加载中".equals(状态)) {
        刷新实时战绩文字();
        预约唯一主任务(() -> 检查全自动登录结果(运行号), 600L);
        return;
      }

      if ("已登录".equals(状态)) {
        熔断器.记录实质进展();
        更新实时看板(3, 48, "✅ 登录成功！正在自动寻路进入" + 获取场景中文名(当前场景) + "...");
        进入全自动寻路阶段(运行号, 550L, true);
        return;
      }

      if ("需要验证码".equals(状态)) {
        String 验型 = 结果.optString("验证码类型", "验证码");
        中止当前流程(
            "🔐 平台触发了" + 验型 + "，已自动停手～请在下方网页完成验证登录后再点「⚡ 一键全自动通关」！",
            2,
            30
        );
        return;
      }

      if ("登录失败".equals(状态)) {
        中止当前流程("❌ 登录失败：" + 报错文案 + "（请核对学号密码后再试）", 2, 25);
        return;
      }

      long 距提交毫秒 = SystemClock.elapsedRealtime() - 登录提交时间戳;
      if ("在登录页".equals(状态) && 登录提交时间戳 > 0L && 距提交毫秒 > 7500L) {
        中止当前流程("⚠️ 长时间仍停留在登录页，请检查学号密码是否正确或下方是否有提示～", 2, 28);
        return;
      }

      刷新实时战绩文字();
      预约唯一主任务(() -> 检查全自动登录结果(运行号), 650L);
    });
  }


  private void 进入全自动寻路阶段(final long 运行号, long 延迟毫秒, boolean 刷新步骤超时) {
    当前阶段 = 流程阶段.全自动_寻路导航;
    if (刷新步骤超时) {
      刷新步骤截止时间();
    }
    预约唯一主任务(() -> 推进全自动寻路(运行号), 延迟毫秒);
  }


  private void 推进全自动寻路(final long 运行号) {
    if (!运行有效(运行号) || !全自动运行中 || 当前阶段 != 流程阶段.全自动_寻路导航) {
      return;
    }
    if (检查并处理步骤超时(运行号)) {
      return;
    }

    final long 当前毫秒 = SystemClock.elapsedRealtime();
    Set<String> 屏蔽菜单集 = 熔断器.获取本轮屏蔽菜单键集(当前毫秒);
    String 导航脚本 = 考评脚本内核.生成导航脚本(当前场景, 最近已提交指纹, 屏蔽菜单集);

    单飞执行脚本(运行号, 导航脚本, 原始值 -> {
      if (!运行有效(运行号) || !全自动运行中 || 当前阶段 != 流程阶段.全自动_寻路导航) {
        return;
      }
      JSONObject 结果 = 解析Js返回Json(原始值);
      if (结果 == null) {
        处理寻路无进展(运行号, "正在等待网页渲染...");
        return;
      }

      String 状态 = 结果.optString("状态", "");
      String 消息 = 结果.optString("消息", "");

      // 1. 待评列表清空确认（P0-3：严禁首轮空表头瞬间假通关，强制连续 2~3 次稳定确认）
      if ("全部评完".equals(状态)) {
        熔断器.标记见过待评列表();
        boolean 文档就绪 = 结果.optBoolean("文档全部就绪", false);
        boolean 明确空态 = 结果.optBoolean("明确空态文案", false);
        if (熔断器.记录空列表确认并判断是否稳定通关(文档就绪, 明确空态)) {
          完成全自动通关收官(运行号, 消息);
          return;
        }
        int 当前确认 = 熔断器.获取空列表连续确认次数();
        int 目标确认 = 明确空态
            ? 全自动规则引擎.空列表明确文案确认次数
            : 全自动规则引擎.空列表普通确认次数;
        更新播报文案("🔍 正在复核待评列表是否已全部清空（稳定确认 " + 当前确认 + "/" + 目标确认 + "）...");
        刷新实时战绩文字();
        预约唯一主任务(() -> 推进全自动寻路(运行号), 1250L);
        return;
      }

      // 只要离开疑似空列表态，立即清零空列表稳定确认计数
      熔断器.重置空列表确认计数();

      // 2. 已打开可编辑打分表
      if ("已在评教页".equals(状态) || "已在考评页".equals(状态)) {
        String 指纹 = 结果.optString("表单指纹", "");
        if (结果.optInt("同屏待评数", 0) > 0) {
          熔断器.标记见过待评列表();
        }
        if (熔断器.是否已成功提交过(指纹)) {
          // 防御极端回退到已提交旧表：绝不直接宣称通关，交由留驻处理器安全决策
          处理刚提交旧表未离开(运行号, 结果.optInt("可编辑控件数", 1), 结果.optInt("同屏待评数", 0) > 0);
          return;
        }
        当前表单指纹 = 指纹;
        本门强制防同档微调 = false;
        本门已获明确成功回执 = false;
        熔断器.记录实质进展();
        当前阶段 = 流程阶段.全自动_填表提交;
        刷新步骤截止时间();
        int 进度 = Math.min(90, 68 + 熔断器.获取已完成门数() * 4);
        更新实时看板(4, 进度, "🎯 已进入打分表，正在全速打分（已完成 " + 熔断器.获取已完成门数() + " 项）...");
        预约唯一主任务(() -> 执行全自动填表与提交(运行号), 420L);
        return;
      }

      // 3. 刚提交的旧表尚未离开（P0-1：绝不提前吞掉剩余课程！）
      if ("刚提交表未离开".equals(状态)) {
        boolean 同屏有列表 = 结果.optBoolean("同屏有列表", false);
        int 可编辑数 = 结果.optInt("可编辑控件数", 1);
        处理刚提交旧表未离开(运行号, 可编辑数, 同屏有列表);
        return;
      }

      // 4. 在待评列表中点开了第一条未评项（实质进展）
      if ("已点课程评价".equals(状态) || "已点考评项".equals(状态)) {
        熔断器.标记见过待评列表();
        熔断器.记录实质进展();
        最近已提交指纹 = "";
        刷新步骤截止时间();
        int 进度 = Math.min(86, 62 + 熔断器.获取已完成门数() * 5);
        更新实时看板(4, 进度, "🚀 " + 消息);
        预约唯一主任务(() -> 推进全自动寻路(运行号), 1300L);
        return;
      }

      // 5. 点击了门户菜单/磁贴/主控/返回列表（P0-4：登记冷却，绝不重置无进展计数与超时！）
      if ("已点教学评价".equals(状态)
          || "已点辅导员考评".equals(状态)
          || "已点主控".equals(状态)
          || "已点返回列表".equals(状态)) {
        String 菜单键 = 结果.optString("菜单键", 状态);
        long 此刻 = SystemClock.elapsedRealtime();
        熔断器.登记菜单已点击(菜单键, 此刻);
        更新实时看板(3, 56, "🧭 " + 消息);
        if (熔断器.评估菜单点击许可(菜单键, 此刻 + 全自动规则引擎.菜单点击冷却毫秒)
            == 全自动规则引擎.菜单点击许可.达到点击上限 && 熔断器.获取连续无进展次数() >= 4) {
          处理寻路无进展(运行号, "⏳ 正在等待右侧业务页加载...");
        } else {
          预约唯一主任务(() -> 推进全自动寻路(运行号), 1400L);
        }
        return;
      }

      // 6. 菜单处于 4.5s 冷却期：静静等待右侧慢加载 iframe，不冲断但累计无进展防死循环
      if ("菜单冷却等待".equals(状态)) {
        处理寻路无进展(运行号, "⏳ " + 消息);
        return;
      }

      // 7. 回到登录页
      if ("在登录页".equals(状态)) {
        boolean 需验证 = 结果.optBoolean("需要验证码", false);
        String 报错 = 结果.optString("报错文案", "");
        if (需验证) {
          中止当前流程("🔐 登录页需要输入验证码，请在下方网页完成登录后再点「⚡ 一键全自动通关」～", 2, 25);
          return;
        }
        if (!报错.isEmpty()) {
          中止当前流程("❌ 登录页提示：" + 报错, 2, 25);
          return;
        }
        if (!本轮全自动已登录过) {
          当前阶段 = 流程阶段.全自动_尝试登录;
          执行全自动登录探测(运行号);
        } else {
          中止当前流程("🔐 登录状态失效回到了登录页，请确认账密或重新点击「⚡ 一键全自动通关」～", 2, 25);
        }
        return;
      }

      处理寻路无进展(运行号, "⏳ " + 消息);
    });
  }


  /**
   * 妥善处理“刚提交完的表单页仍停在原地”场景：
   * - 若在 window.open 弹出子窗且已获明确成功回执，等 1 拍后主动关闭子窗露出底层列表继续连评；
   * - 仅当辅导员单表考评（从未见过待评列表、已获明确成功回执、无同屏列表且表单只读或稳定留驻 2 拍）才收官；
   * - 多门评教场景绝不假通关，等待 4 拍无跳转则安全暂停提醒手动返回列表续评。
   */
  private void 处理刚提交旧表未离开(final long 运行号, int 可编辑数, boolean 同屏有列表) {
    int 留驻次数 = 熔断器.递增同旧表留驻次数();

    // 情况 1：在弹出子窗里提交成功但子窗没自动 window.close() → 等 1 拍后自动关闭子窗露出主列表
    if (存在弹出子窗() && 本门已获明确成功回执) {
      if (留驻次数 >= 2) {
        关闭并销毁弹出子窗(获取当前活动网页());
        最近已提交指纹 = "";
        熔断器.重置同旧表留驻次数();
        更新播报文案("🪟 已自动关闭完成弹窗，正在主列表检查下一门...");
        预约唯一主任务(() -> 推进全自动寻路(运行号), 950L);
        return;
      }
      更新播报文案("⏳ 上一项已提交成功，等待弹窗自动关闭...");
      预约唯一主任务(() -> 推进全自动寻路(运行号), 1200L);
      return;
    }

    // 情况 2：辅导员单表考评（无待评列表）且已收到明确“保存成功/提交成功”回执
    boolean 是辅导员单表模式 = 本地配置仓库.场景_辅导员打分.equals(当前场景)
        && !熔断器.是否曾见过待评列表()
        && !同屏有列表;
    if (是辅导员单表模式 && 本门已获明确成功回执 && (可编辑数 == 0 || 留驻次数 >= 2)) {
      完成全自动通关收官(运行号, "辅导员考评表已保存并确认提交成功！");
      return;
    }

    // 情况 3：等待页面跳转回列表（最多等 4 拍，超时绝不假通关，诚实停手防漏评剩余课程）
    if (留驻次数 >= 4) {
      中止当前流程(
          "⏸ 上一项已提交但学校页面未自动返回待评列表，已暂停防止漏评剩余课程～请手动点回列表后再点「⚡ 一键全自动通关」继续！",
          4,
          82
      );
      return;
    }

    更新播报文案("⏳ 正在等待学校页面跳回待评列表（" + 留驻次数 + "/4）...");
    刷新实时战绩文字();
    预约唯一主任务(() -> 推进全自动寻路(运行号), 1250L);
  }


  private void 处理寻路无进展(final long 运行号, String 过渡提示) {
    if (熔断器.记录无进展并检查熔断()) {
      中止当前流程(
          "⚠️ 连续多次未识别到新页面进展，已自动停机防空转～可手动点进页面后点「✨ 仅填当前页」，或在高级设置点「📋 复制脱敏页面诊断」排查！",
          3,
          50
      );
      return;
    }
    更新播报文案(过渡提示);
    刷新实时战绩文字();
    预约唯一主任务(() -> 推进全自动寻路(运行号), 1300L);
  }


  private void 执行全自动填表与提交(final long 运行号) {
    if (!运行有效(运行号) || !全自动运行中 || 当前阶段 != 流程阶段.全自动_填表提交) {
      return;
    }
    if (检查并处理步骤超时(运行号)) {
      return;
    }

    if (熔断器.达到总门数上限()) {
      完成全自动通关收官(运行号, "已达到单轮安全上限（" + 熔断器.获取已完成门数() + " 项），先稳稳收官！");
      return;
    }

    if (!熔断器.允许尝试填表(当前表单指纹)) {
      中止当前流程(
          "🛡️ 同一张打分表连续尝试已达上限，已触发防死循环熔断！请查看下方网页是否有未填项或特殊限制～",
          4,
          78
      );
      return;
    }

    final boolean 需要自动提交 = 自动提交勾选框.isChecked();
    final boolean 启用防全选一样 = 防全选一样勾选框.isChecked() || 本门强制防同档微调;
    String 当前评语 = 读取输入文本(好评语输入框).trim();
    if (当前评语.isEmpty()) {
      当前评语 = 配置仓库.读取场景评语(当前场景);
    }

    final int 本次提交轮次 = ++当前提交轮次;
    String 填充脚本 = 考评脚本内核.生成一键最优填充脚本(需要自动提交, 当前评语, 启用防全选一样);

    单飞执行脚本(运行号, 填充脚本, 原始值 -> {
      if (!运行有效(运行号) || !全自动运行中 || 本次提交轮次 != 当前提交轮次) {
        return;
      }
      JSONObject 结果 = 解析Js返回Json(原始值);
      if (结果 == null) {
        中止当前流程("⚠️ 未读到打分表内容，已暂停全自动，请确认网页加载完成后重试～", 4, 70);
        return;
      }

      String 返回指纹 = 结果.optString("表单指纹", "");
      if (!返回指纹.isEmpty()) {
        当前表单指纹 = 返回指纹;
      }

      int 数字框 = 结果.optInt("填充数字框", 0);
      int 下拉框 = 结果.optInt("填充下拉框", 0);
      int 单选组 = 结果.optInt("填充单选组", 0);
      int 评语数 = 结果.optInt("填充评语", 0);
      int 微调数 = 结果.optInt("防同档微调数", 0);
      boolean 已触发提交 = 结果.optBoolean("已触发保存", false);
      String 提交按钮文案 = 结果.optString("保存按钮文案", "提交");
      int 总计 = 数字框 + 下拉框 + 单选组 + 评语数;

      if (总计 == 0) {
        中止当前流程("🤔 这张页面里没有找到可填的打分题，已暂停全自动，请滑下去看一眼～", 4, 72);
        return;
      }

      String 明细 = 拼接填充明细(数字框, 下拉框, 单选组, 评语数);
      String 微调文案 = 拼接微调说明(微调数, 结果.optJSONArray("微调说明"));

      if (!需要自动提交) {
        中止当前流程(
            "✅ 已全自动填满本页（" + 明细 + "）" + 微调文案 + "！因你在高级设置里关闭了自动提交，滑下去确认后自己点【提交】吧～",
            4,
            88
        );
        return;
      }

      if (!已触发提交) {
        中止当前流程(
            "✅ 已填满本页（" + 明细 + "）" + 微调文案 + "，但没识别到提交按钮，请滑下去亲自点【提交】！",
            4,
            85
        );
        return;
      }

      当前阶段 = 流程阶段.全自动_等待提交回执;
      提交后同页等待计数 = 0;
      刷新步骤截止时间();
      int 进度 = Math.min(92, 74 + 熔断器.获取已完成门数() * 4);
      更新实时看板(
          4,
          进度,
          "⚡ 已秒填（" + 明细 + "）" + 微调文案 + "并点击【" + 提交按钮文案 + "】，等待学校回执..."
      );

      预约唯一主任务(() -> 检查提交后页面跃迁(运行号, 本次提交轮次), 1500L);
    });
  }


  private void 处理全自动提交成功回执(final long 运行号, String 成功原文) {
    if (!运行有效(运行号) || !全自动运行中) {
      return;
    }
    当前提交轮次++;
    熔断器.记录提交成功(当前表单指纹);
    最近已提交指纹 = 当前表单指纹;
    本门强制防同档微调 = false;

    int 已完成 = 熔断器.获取已完成门数();
    if (!自动连评勾选框.isChecked()) {
      完成全自动通关收官(运行号, "本项已成功提交（" + 截断短文(成功原文, 24) + "）！");
      return;
    }

    if (熔断器.达到总门数上限()) {
      完成全自动通关收官(运行号, "已连续完成 " + 已完成 + " 项达到安全上限！");
      return;
    }

    int 进度 = Math.min(95, 78 + 已完成 * 4);
    更新实时看板(4, 进度, "🎉 第 " + 已完成 + " 项提交成功！正在自动寻找下一项...");
    进入全自动寻路阶段(运行号, 1100L, true);
  }


  private void 检查提交后页面跃迁(final long 运行号, final int 期望提交轮次) {
    if (!运行有效(运行号)
        || !全自动运行中
        || 当前阶段 != 流程阶段.全自动_等待提交回执
        || 期望提交轮次 != 当前提交轮次) {
      return;
    }
    if (检查并处理步骤超时(运行号)) {
      return;
    }

    long 此刻 = SystemClock.elapsedRealtime();
    String 导航脚本 = 考评脚本内核.生成导航脚本(
        当前场景,
        当前表单指纹,
        熔断器.获取本轮屏蔽菜单键集(此刻)
    );

    单飞执行脚本(运行号, 导航脚本, 原始值 -> {
      if (!运行有效(运行号)
          || !全自动运行中
          || 当前阶段 != 流程阶段.全自动_等待提交回执
          || 期望提交轮次 != 当前提交轮次) {
        return;
      }
      JSONObject 结果 = 解析Js返回Json(原始值);
      if (结果 == null) {
        预约唯一主任务(() -> 检查提交后页面跃迁(运行号, 期望提交轮次), 1100L);
        return;
      }

      String 状态 = 结果.optString("状态", "");

      // 1. 提交后页面直接跳回疑似空列表：先记本门成功，再进入寻路走 P0-3 连续稳定确认（绝不一步跳过复核！）
      if ("全部评完".equals(状态)) {
        熔断器.记录提交成功(当前表单指纹);
        最近已提交指纹 = 当前表单指纹;
        更新实时看板(4, 92, "🔍 提交后已返回列表，正在稳定复核是否全部清空...");
        进入全自动寻路阶段(运行号, 1200L, true);
        return;
      }

      // 2. 提交后页面无弹窗直接切到了另一门全新打分表（因指纹现已免疫动态总分变化，新指纹代表真实换课）
      if ("已在评教页".equals(状态) || "已在考评页".equals(状态)) {
        String 新指纹 = 结果.optString("表单指纹", "");
        if (!新指纹.isEmpty() && !新指纹.equals(当前表单指纹)) {
          熔断器.记录提交成功(当前表单指纹);
          最近已提交指纹 = 当前表单指纹;
          当前表单指纹 = 新指纹;
          本门强制防同档微调 = false;
          本门已获明确成功回执 = false;
          if (!自动连评勾选框.isChecked()) {
            完成全自动通关收官(运行号, "本项已提交并切至下一项（你关闭了自动连评）");
            return;
          }
          当前阶段 = 流程阶段.全自动_填表提交;
          更新实时看板(4, Math.min(92, 76 + 熔断器.获取已完成门数() * 4), "🚀 自动进入下一门打分表...");
          预约唯一主任务(() -> 执行全自动填表与提交(运行号), 450L);
          return;
        }
      }

      // 3. 页面仍停留在刚刚提交的同一张打分表
      if ("刚提交表未离开".equals(状态) || "已在评教页".equals(状态) || "已在考评页".equals(状态)) {
        int 可编辑数 = 结果.optInt("可编辑控件数", 1);
        // 若提交后整表已变成只读禁用（硬证据：已提交保存），直接记功转入寻路收尾
        if (可编辑数 == 0) {
          本门已获明确成功回执 = true;
          处理全自动提交成功回执(运行号, "表单已保存并锁定");
          return;
        }
        提交后同页等待计数++;
        if (提交后同页等待计数 >= 5) {
          中止当前流程(
              "⏸ 提交后页面仍停在当前打分表且未收到成功提示，已停手防重复提交～请滑下去确认结果！",
              4,
              82
          );
          return;
        }
        刷新实时战绩文字();
        预约唯一主任务(() -> 检查提交后页面跃迁(运行号, 期望提交轮次), 1200L);
        return;
      }

      // 4. 提交后页面已实质跳回待评列表并自动点开了下一门 / 或点开了返回列表
      if ("已点课程评价".equals(状态) || "已点考评项".equals(状态) || "已点返回列表".equals(状态)) {
        熔断器.标记见过待评列表();
        熔断器.记录提交成功(当前表单指纹);
        最近已提交指纹 = "";
        本门强制防同档微调 = false;
        本门已获明确成功回执 = false;
        if (!自动连评勾选框.isChecked()) {
          完成全自动通关收官(运行号, "本项已提交成功（你关闭了自动连评）");
          return;
        }
        更新实时看板(4, Math.min(92, 76 + 熔断器.获取已完成门数() * 4), "🚀 " + 结果.optString("消息", ""));
        进入全自动寻路阶段(运行号, 1250L, true);
        return;
      }

      if ("已点教学评价".equals(状态) || "已点辅导员考评".equals(状态) || "已点主控".equals(状态)) {
        熔断器.记录提交成功(当前表单指纹);
        最近已提交指纹 = 当前表单指纹;
        熔断器.登记菜单已点击(结果.optString("菜单键", 状态), SystemClock.elapsedRealtime());
        进入全自动寻路阶段(运行号, 1300L, true);
        return;
      }

      if ("在登录页".equals(状态)) {
        中止当前流程("🔐 登录状态过期返回登录页，已暂停全自动，重新点「⚡ 一键全自动通关」即可继续～", 2, 25);
        return;
      }

      预约唯一主任务(() -> 检查提交后页面跃迁(运行号, 期望提交轮次), 1200L);
    });
  }


  private void 完成全自动通关收官(long 运行号, String 附加说明) {
    if (!运行有效(运行号)) {
      return;
    }
    int 已完成 = 熔断器.获取已完成门数();
    String 总耗时 = 全自动规则引擎.格式化耗时文案(
        全自动启动时间戳 > 0L ? (SystemClock.elapsedRealtime() - 全自动启动时间戳) : 0L
    );
    String 场景名 = 获取场景中文名(当前场景);

    取消挂起主任务();
    取消在飞看门狗();
    当前在飞网页视图 = null;
    单飞协调器.停止当前运行();
    当前提交轮次++;
    全自动运行中 = false;
    当前阶段 = 流程阶段.空闲;
    刷新运行态按钮外观();

    String 战报文案;
    if (已完成 > 0) {
      战报文案 = "🎉 全自动通关！【" + 场景名 + "】共完成 " + 已完成 + " 项，总耗时 " + 总耗时 + "～";
    } else {
      战报文案 = "🎉 【" + 场景名 + "】确认完毕：没有剩余待评项啦（耗时 " + 总耗时 + "）！";
    }

    更新阶段胶囊与进度(5, 100);
    战绩统计文本.setText("🎉 通关 · " + 已完成 + " 项 / " + 总耗时);
    播报状态文本.setText(战报文案);

    if (!isFinishing() && !isDestroyed()) {
      String 弹窗正文 = (已完成 > 0
          ? ("本次已全自动完成 " + 已完成 + " 项" + 场景名 + "，总耗时 " + 总耗时 + "！")
          : ("当前【" + 场景名 + "】已连续复核确认无剩余待评项，耗时 " + 总耗时 + "！"))
          + (附加说明 != null && !附加说明.trim().isEmpty() ? ("\n\n" + 附加说明.trim()) : "");
      new AlertDialog.Builder(this)
          .setTitle("🎉 全自动通关啦！")
          .setMessage(弹窗正文)
          .setPositiveButton("太爽啦", null)
          .show();
    }
  }


  private void 手动紧急停止() {
    int 已完成 = 熔断器.获取已完成门数();
    String 文案 = 已完成 > 0
        ? ("⏹ 已紧急停止全自动（刚刚已完成 " + 已完成 + " 项），你可以随时手动接管哦～")
        : "⏹ 已紧急停止全自动，你可以随时手动操作下方网页～";
    中止当前流程(文案, 0, 0);
    提示短消息("已停止全自动");
  }


  // ==================== 高级抽屉内的分步手动兜底（同样接入单飞锁） ====================

  private void 点击手动仅登录() {
    String 目标入口网址 = 本地配置仓库.规范化场景网址(读取输入文本(网址输入框), 当前场景);
    String 学号 = 读取输入文本(学号输入框).trim();
    String 密码 = 读取输入文本(密码输入框);
    if (学号.isEmpty() || 密码.isEmpty()) {
      更新播报文案("😊 先在上面填好学号和密码，再点「🔑 仅登录」哦！");
      提示短消息("请先输入学号和密码");
      return;
    }

    网址输入框.setText(目标入口网址);
    保存当前表单配置();
    final long 新运行号 = 开始手动流程(流程阶段.手动_等待登录页);
    更新实时看板(2, 30, "🔑 手动单步：正在填写学号密码并尝试登录...");

    WebView 活动页 = 获取当前活动网页();
    String 当前网址 = 活动页 != null ? 活动页.getUrl() : "";
    if (活动页 != null && 全自动规则引擎.网址主机端口匹配(当前网址, 目标入口网址)) {
      预约唯一主任务(() -> 执行手动自动登录(新运行号), 180L);
    } else {
      加载主窗口网址(目标入口网址);
      预约唯一主任务(() -> {
        if (运行有效(新运行号) && 当前阶段 == 流程阶段.手动_等待登录页) {
          执行手动自动登录(新运行号);
        }
      }, 2400L);
    }
  }


  private void 执行手动自动登录(final long 运行号) {
    if (!运行有效(运行号) || 当前阶段 != 流程阶段.手动_等待登录页) {
      return;
    }
    if (检查并处理步骤超时(运行号)) {
      return;
    }

    String 脚本 = 考评脚本内核.生成自动登录脚本(
        读取输入文本(学号输入框).trim(),
        读取输入文本(密码输入框)
    );
    单飞执行脚本(运行号, 脚本, 原始值 -> {
      if (!运行有效(运行号) || 当前阶段 != 流程阶段.手动_等待登录页) {
        return;
      }
      JSONObject 结果 = 解析Js返回Json(原始值);
      if (结果 == null) {
        预约唯一主任务(() -> 执行手动自动登录(运行号), 900L);
        return;
      }
      String 状态 = 结果.optString("状态", "");
      if ("需要验证码".equals(状态)) {
        中止当前流程("🔐 检测到验证码，请在下方网页手动输完再登录～", 2, 25);
        return;
      }
      if ("非登录页".equals(状态)) {
        中止当前流程("🟢 看起来已经登录过啦，直接点「🧭 仅去目标页」或「⚡ 一键全自动通关」吧！", 2, 40);
        return;
      }
      if ("已提交".equals(状态) || "登录中".equals(状态)) {
        当前阶段 = 流程阶段.手动_等待登录跳转;
        登录提交时间戳 = SystemClock.elapsedRealtime();
        更新播报文案("⏳ 已提交登录，等待学校页面响应...");
        预约唯一主任务(() -> 检查手动登录跳转(运行号), 750L);
        return;
      }
      预约唯一主任务(() -> 执行手动自动登录(运行号), 900L);
    });
  }


  private void 检查手动登录跳转(final long 运行号) {
    if (!运行有效(运行号) || 当前阶段 != 流程阶段.手动_等待登录跳转) {
      return;
    }
    if (检查并处理步骤超时(运行号)) {
      return;
    }

    单飞执行脚本(运行号, 考评脚本内核.生成登录结果检查脚本(), 原始值 -> {
      if (!运行有效(运行号) || 当前阶段 != 流程阶段.手动_等待登录跳转) {
        return;
      }
      JSONObject 结果 = 解析Js返回Json(原始值);
      if (结果 == null) {
        预约唯一主任务(() -> 检查手动登录跳转(运行号), 750L);
        return;
      }
      String 状态 = 结果.optString("状态", "");
      if ("加载中".equals(状态)) {
        预约唯一主任务(() -> 检查手动登录跳转(运行号), 600L);
        return;
      }
      if ("已登录".equals(状态)) {
        中止当前流程("✅ 手动登录成功！可以点「🧭 仅去目标页」或直接点「⚡ 一键全自动通关」～", 2, 45);
        return;
      }
      if ("需要验证码".equals(状态)) {
        中止当前流程("🔐 登录触发验证码，请在下方网页手动输入完成登录～", 2, 25);
        return;
      }
      if ("登录失败".equals(状态)) {
        中止当前流程("❌ 登录失败：" + 结果.optString("报错文案", ""), 2, 20);
        return;
      }
      if ("在登录页".equals(状态) && SystemClock.elapsedRealtime() - 登录提交时间戳 > 7000L) {
        中止当前流程("⚠️ 仍停留在登录页，请核对学号密码或下方网页提示～", 2, 25);
        return;
      }
      预约唯一主任务(() -> 检查手动登录跳转(运行号), 700L);
    });
  }


  private void 点击手动仅去目标页() {
    保存当前表单配置();
    熔断器.全部重置();
    final long 新运行号 = 开始手动流程(流程阶段.手动_导航至目标页);
    更新实时看板(3, 55, "🧭 手动单步：正在寻路进入" + 获取场景中文名(当前场景) + "...");
    推进手动导航(新运行号);
  }


  private void 推进手动导航(final long 运行号) {
    if (!运行有效(运行号) || 当前阶段 != 流程阶段.手动_导航至目标页) {
      return;
    }
    if (检查并处理步骤超时(运行号)) {
      return;
    }

    long 此刻 = SystemClock.elapsedRealtime();
    String 导航脚本 = 考评脚本内核.生成导航脚本(当前场景, "", 熔断器.获取本轮屏蔽菜单键集(此刻));
    单飞执行脚本(运行号, 导航脚本, 原始值 -> {
      if (!运行有效(运行号) || 当前阶段 != 流程阶段.手动_导航至目标页) {
        return;
      }
      JSONObject 结果 = 解析Js返回Json(原始值);
      if (结果 == null) {
        预约唯一主任务(() -> 推进手动导航(运行号), 1100L);
        return;
      }
      String 状态 = 结果.optString("状态", "");
      String 消息 = 结果.optString("消息", "");
      if ("已在评教页".equals(状态) || "已在考评页".equals(状态)) {
        中止当前流程("🎯 已经打开打分表啦！可以点「✨ 仅填当前页」进行填充～", 4, 72);
        return;
      }
      if ("全部评完".equals(状态)) {
        if (熔断器.记录空列表确认并判断是否稳定通关(
            结果.optBoolean("文档全部就绪", false),
            结果.optBoolean("明确空态文案", false))) {
          中止当前流程("🎉 " + 消息, 5, 100);
          return;
        }
        更新播报文案("🔍 正在复核列表是否全部清空...");
        预约唯一主任务(() -> 推进手动导航(运行号), 1200L);
        return;
      }
      熔断器.重置空列表确认计数();
      if ("已点课程评价".equals(状态) || "已点考评项".equals(状态)) {
        更新播报文案("🧭 " + 消息);
        预约唯一主任务(() -> 推进手动导航(运行号), 1250L);
        return;
      }
      if ("已点教学评价".equals(状态)
          || "已点辅导员考评".equals(状态)
          || "已点主控".equals(状态)
          || "已点返回列表".equals(状态)) {
        熔断器.登记菜单已点击(结果.optString("菜单键", 状态), SystemClock.elapsedRealtime());
        更新播报文案("🧭 " + 消息);
        预约唯一主任务(() -> 推进手动导航(运行号), 1350L);
        return;
      }
      if ("在登录页".equals(状态)) {
        中止当前流程("🔑 当前还在登录页，请先登录哦～", 2, 20);
        return;
      }
      预约唯一主任务(() -> 推进手动导航(运行号), 1200L);
    });
  }


  private void 点击手动仅填当前页() {
    保存当前表单配置();
    中止当前流程(null, 4, 75);
    final long 运行号 = 单飞协调器.开启新运行();
    boolean 自动提交 = 自动提交勾选框.isChecked();
    boolean 防同档 = 防全选一样勾选框.isChecked();
    String 评语 = 读取输入文本(好评语输入框).trim();
    if (评语.isEmpty()) {
      评语 = 配置仓库.读取场景评语(当前场景);
    }

    更新实时看板(4, 80, "✨ 正在一键填满当前打分页...");
    单飞执行脚本(
        运行号,
        考评脚本内核.生成一键最优填充脚本(自动提交, 评语, 防同档),
        原始值 -> {
          JSONObject 结果 = 解析Js返回Json(原始值);
          if (结果 == null) {
            更新播报文案("⚠️ 没读到当前页面内容，确认打开打分表后再点一次试试～");
            return;
          }
          int 数字框 = 结果.optInt("填充数字框", 0);
          int 下拉框 = 结果.optInt("填充下拉框", 0);
          int 单选组 = 结果.optInt("填充单选组", 0);
          int 评语数 = 结果.optInt("填充评语", 0);
          int 微调数 = 结果.optInt("防同档微调数", 0);
          boolean 已提交 = 结果.optBoolean("已触发保存", false);
          String 按钮文案 = 结果.optString("保存按钮文案", "提交");

          if (数字框 + 下拉框 + 单选组 + 评语数 == 0) {
            更新播报文案("🤔 这页还没找到要打分的题目，先进入具体打分表再点「✨ 仅填当前页」哦～");
            return;
          }

          String 明细 = 拼接填充明细(数字框, 下拉框, 单选组, 评语数);
          String 微调 = 拼接微调说明(微调数, 结果.optJSONArray("微调说明"));
          if (已提交) {
            更新实时看板(5, 100, "🎉 已填好并点【" + 按钮文案 + "】！（" + 明细 + "）" + 微调);
          } else {
            更新实时看板(4, 90, "🎉 已填好当前页（" + 明细 + "）" + 微调 + "！滑下去瞄一眼即可提交～");
          }
        }
    );
  }


  private void 复制脱敏反馈信息() {
    WebView 活动页 = 获取当前活动网页();
    if (活动页 == null) {
      return;
    }
    活动页.evaluateJavascript(考评脚本内核.生成匿名诊断脚本(), 原始值 -> {
      String 诊断正文 = 拆包Js返回字符串(原始值);
      if (诊断正文 == null || 诊断正文.trim().isEmpty()) {
        提示短消息("暂时还没读到网页结构，请等网页加载完再试");
        return;
      }
      ClipboardManager 剪贴板 = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
      if (剪贴板 != null) {
        剪贴板.setPrimaryClip(ClipData.newPlainText("哈基米脱敏页面诊断", 诊断正文));
        更新播报文案("📋 已复制脱敏页面骨架到剪贴板（绝不含学号、密码或姓名），可直接发给开发者排障！");
        提示短消息("已复制脱敏页面诊断");
      }
    });
  }


  // ==================== 单飞调度、唯一槽位与状态工具 ====================

  private void 预约唯一主任务(Runnable 任务, long 延迟毫秒) {
    取消挂起主任务();
    if (主线程调度器 == null || 任务 == null) {
      return;
    }
    // 执行开始时主动清空槽位引用，使 待执行主任务 严格代表“尚有未触发的挂起主任务”
    final Runnable 包装任务 = new Runnable() {
      @Override
      public void run() {
        if (待执行主任务 == this) {
          待执行主任务 = null;
        }
        任务.run();
      }
    };
    待执行主任务 = 包装任务;
    主线程调度器.postDelayed(包装任务, Math.max(0L, 延迟毫秒));
  }


  private void 取消挂起主任务() {
    if (主线程调度器 != null && 待执行主任务 != null) {
      主线程调度器.removeCallbacks(待执行主任务);
    }
    待执行主任务 = null;
  }


  private void 取消在飞看门狗() {
    if (主线程调度器 != null && 在飞看门狗任务 != null) {
      主线程调度器.removeCallbacks(在飞看门狗任务);
    }
    在飞看门狗任务 = null;
  }


  /**
   * 8 秒在飞回调看门狗兜底：若页面切跳或销毁吞掉 evaluateJavascript 回调，
   * 自动强制解锁并按当前阶段恢复推进或触发超时熔断，彻底杜绝单飞锁永久僵死。
   */
  private void 处理在飞回调丢失恢复(final long 运行号) {
    if (!运行有效(运行号) || 当前阶段 == 流程阶段.空闲) {
      return;
    }
    if (检查并处理步骤超时(运行号)) {
      return;
    }
    if (全自动运行中) {
      if (当前阶段 == 流程阶段.全自动_核对入口 || 当前阶段 == 流程阶段.全自动_尝试登录) {
        预约唯一主任务(() -> 执行全自动登录探测(运行号), 350L);
      } else if (当前阶段 == 流程阶段.全自动_等待登录结果) {
        预约唯一主任务(() -> 检查全自动登录结果(运行号), 350L);
      } else if (当前阶段 == 流程阶段.全自动_寻路导航) {
        处理寻路无进展(运行号, "⏳ 网页切换中响应偏慢，正在自动重连检测...");
      } else if (当前阶段 == 流程阶段.全自动_填表提交 || 当前阶段 == 流程阶段.全自动_等待提交回执) {
        // 填表或提交期间若页面直接跳走吞掉回调，转入寻路阶段核对当前最新页面状态
        进入全自动寻路阶段(运行号, 450L, false);
      }
      return;
    }

    if (当前阶段 == 流程阶段.手动_等待登录页) {
      预约唯一主任务(() -> 执行手动自动登录(运行号), 350L);
    } else if (当前阶段 == 流程阶段.手动_等待登录跳转) {
      预约唯一主任务(() -> 检查手动登录跳转(运行号), 350L);
    } else if (当前阶段 == 流程阶段.手动_导航至目标页) {
      预约唯一主任务(() -> 推进手动导航(运行号), 350L);
    }
  }


  private void 单飞执行脚本(
      final long 期望运行号,
      String 脚本源码,
      final ValueCallback<String> 回调
  ) {
    final WebView 活动页 = 获取当前活动网页();
    if (活动页 == null || isFinishing() || isDestroyed()) {
      return;
    }
    final long 步序号 = 单飞协调器.尝试申请单飞令牌(期望运行号);
    if (步序号 < 0L) {
      // 已有异步调用在飞或运行号过期，严厉拦截防并发双发
      return;
    }
    当前在飞网页视图 = 活动页;
    取消在飞看门狗();
    if (主线程调度器 != null) {
      在飞看门狗任务 = () -> {
        if (单飞协调器.强制释放指定在飞步(期望运行号, 步序号)) {
          当前在飞网页视图 = null;
          在飞看门狗任务 = null;
          处理在飞回调丢失恢复(期望运行号);
        }
      };
      主线程调度器.postDelayed(在飞看门狗任务, 在飞回调看门狗超时毫秒);
    }

    活动页.evaluateJavascript(脚本源码, 原始值 -> {
      if (!单飞协调器.校验并释放单飞令牌(期望运行号, 步序号)) {
        return;
      }
      取消在飞看门狗();
      当前在飞网页视图 = null;
      if (回调 != null) {
        回调.onReceiveValue(原始值);
      }
    });
  }


  private long 开始全自动流程() {
    取消挂起主任务();
    取消在飞看门狗();
    当前在飞网页视图 = null;
    long 新运行号 = 单飞协调器.开启新运行();
    当前提交轮次++;
    全自动运行中 = true;
    当前阶段 = 流程阶段.全自动_核对入口;
    熔断器.全部重置();
    全自动启动时间戳 = SystemClock.elapsedRealtime();
    登录提交时间戳 = 0L;
    本轮全自动已登录过 = false;
    本门强制防同档微调 = false;
    本门已获明确成功回执 = false;
    当前表单指纹 = "";
    最近已提交指纹 = "";
    提交后同页等待计数 = 0;
    刷新步骤截止时间();
    刷新运行态按钮外观();
    return 新运行号;
  }


  private long 开始手动流程(流程阶段 新阶段) {
    取消挂起主任务();
    取消在飞看门狗();
    当前在飞网页视图 = null;
    long 新运行号 = 单飞协调器.开启新运行();
    当前提交轮次++;
    全自动运行中 = false;
    当前阶段 = 新阶段;
    登录提交时间戳 = 0L;
    刷新步骤截止时间();
    刷新运行态按钮外观();
    return 新运行号;
  }


  private void 中止当前流程(String 提示文案, int 展示阶段号, int 展示进度) {
    取消挂起主任务();
    取消在飞看门狗();
    当前在飞网页视图 = null;
    单飞协调器.停止当前运行();
    当前提交轮次++;
    全自动运行中 = false;
    当前阶段 = 流程阶段.空闲;
    本门强制防同档微调 = false;
    本门已获明确成功回执 = false;
    提交后同页等待计数 = 0;
    刷新运行态按钮外观();
    if (提示文案 != null) {
      更新阶段胶囊与进度(展示阶段号, 展示进度);
      刷新实时战绩文字();
      更新播报文案(提示文案);
    }
  }


  private void 刷新步骤截止时间() {
    单步截止时间戳 = SystemClock.elapsedRealtime() + 单步超时毫秒;
  }


  private boolean 运行有效(long 期望运行号) {
    return 获取当前活动网页() != null
        && !isFinishing()
        && !isDestroyed()
        && 期望运行号 == 单飞协调器.获取当前运行号();
  }


  private boolean 检查并处理步骤超时(long 运行号) {
    if (SystemClock.elapsedRealtime() > 单步截止时间戳) {
      中止当前流程(
          "⏰ 当前步骤等待超时，已自动停手～你可以点高级设置里的「📋 复制脱敏页面诊断」或手动操作后重试！",
          0,
          0
      );
      return true;
    }
    return !运行有效(运行号);
  }


  private String 获取场景中文名(String 场景) {
    return 本地配置仓库.场景_辅导员打分.equals(场景) ? "给辅导员打分" : "给老师评教";
  }


  private String 截断短文(String 原文, int 最大长度) {
    if (原文 == null) {
      return "";
    }
    String 清理 = 原文.replaceAll("\\s+", " ").trim();
    return 清理.length() > 最大长度 ? (清理.substring(0, 最大长度) + "...") : 清理;
  }


  private String 拼接填充明细(int 数字框, int 下拉框, int 单选组, int 评语数) {
    StringBuilder 缓冲 = new StringBuilder();
    if (单选组 > 0) {
      缓冲.append(单选组).append(" 题单选");
    }
    if (数字框 > 0) {
      if (缓冲.length() > 0) {
        缓冲.append("、");
      }
      缓冲.append(数字框).append(" 个打分框");
    }
    if (下拉框 > 0) {
      if (缓冲.length() > 0) {
        缓冲.append("、");
      }
      缓冲.append(下拉框).append(" 个下拉");
    }
    if (评语数 > 0) {
      if (缓冲.length() > 0) {
        缓冲.append("、");
      }
      缓冲.append(评语数).append(" 个评语");
    }
    return 缓冲.toString();
  }


  private String 拼接微调说明(int 微调数, JSONArray 说明数组) {
    if (微调数 <= 0 || 说明数组 == null || 说明数组.length() == 0) {
      return "";
    }
    StringBuilder 缓冲 = new StringBuilder("；防同档微调：");
    for (int 序号 = 0; 序号 < 说明数组.length(); 序号++) {
      if (序号 > 0) {
        缓冲.append("，");
      }
      缓冲.append(说明数组.optString(序号, ""));
    }
    return 缓冲.toString();
  }


  private void 切换控制面板折叠状态(boolean 展开) {
    控制面板已展开 = 展开;
    折叠控制容器.setVisibility(展开 ? View.VISIBLE : View.GONE);
    折叠切换按钮.setText(展开 ? "收起" : "展开");
    刷新运行态按钮外观();
  }


  private void 切换高级抽屉展开状态(boolean 展开) {
    高级抽屉已展开 = 展开;
    高级抽屉容器.setVisibility(展开 ? View.VISIBLE : View.GONE);
    高级抽屉切换按钮.setText(展开 ? "🛠 高级设置与分步手动 ▾" : "🛠 高级设置与分步手动 ▸");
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


  // ==================== 原生组件工厂 ====================

  private Button 创建霓虹主按钮(String 文案) {
    Button 按钮 = new Button(this);
    按钮.setText(文案);
    按钮.setTextColor(颜色_主文字);
    按钮.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
    按钮.setTypeface(Typeface.DEFAULT_BOLD);
    按钮.setAllCaps(false);
    按钮.setGravity(Gravity.CENTER);
    按钮.setBackground(构建霓虹主按钮背景());
    return 按钮;
  }


  private Drawable 构建霓虹主按钮背景() {
    GradientDrawable 常规渐变 = new GradientDrawable(
        GradientDrawable.Orientation.LEFT_RIGHT,
        new int[]{颜色_霓虹主紫, 颜色_霓虹高光}
    );
    常规渐变.setCornerRadius(转像素(12));
    常规渐变.setStroke(转像素(1), 颜色_标签边框亮);

    GradientDrawable 按下渐变 = new GradientDrawable(
        GradientDrawable.Orientation.LEFT_RIGHT,
        new int[]{颜色_霓虹主紫按下, 颜色_霓虹主紫}
    );
    按下渐变.setCornerRadius(转像素(12));
    按下渐变.setStroke(转像素(1), 颜色_主文字);

    StateListDrawable 状态图 = new StateListDrawable();
    状态图.addState(new int[]{android.R.attr.state_pressed}, 按下渐变);
    状态图.addState(new int[]{}, 常规渐变);
    return 状态图;
  }


  private void 应用实心按钮背景(Button 按钮, int 默认颜色, int 按下颜色, int 圆角Dp) {
    StateListDrawable 状态背景 = new StateListDrawable();
    状态背景.addState(
        new int[]{android.R.attr.state_pressed},
        创建圆角背景(按下颜色, 0, 圆角Dp, 0)
    );
    状态背景.addState(
        new int[]{},
        创建圆角背景(默认颜色, 0, 圆角Dp, 0)
    );
    按钮.setBackground(状态背景);
  }


  private Button 创建场景标签按钮(String 文案) {
    Button 标签按钮 = new Button(this);
    标签按钮.setText(文案);
    标签按钮.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
    标签按钮.setAllCaps(false);
    标签按钮.setSingleLine(true);
    标签按钮.setEllipsize(TextUtils.TruncateAt.END);
    标签按钮.setMinHeight(转像素(40));
    标签按钮.setMinimumHeight(转像素(40));
    标签按钮.setMinWidth(0);
    标签按钮.setMinimumWidth(0);
    标签按钮.setPadding(转像素(6), 0, 转像素(6), 0);
    标签按钮.setGravity(Gravity.CENTER);
    return 标签按钮;
  }


  private TextView 创建小节标签(String 文本) {
    TextView 标签 = new TextView(this);
    标签.setText(文本);
    标签.setTextColor(颜色_副文字);
    标签.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
    return 标签;
  }


  private TextView 创建开关说明文字(String 文本) {
    TextView 说明 = new TextView(this);
    说明.setText(文本);
    说明.setTextColor(颜色_提示文字);
    说明.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.8f);
    说明.setPadding(转像素(30), 0, 转像素(4), 0);
    return 说明;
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
    勾选框.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.3f);
    勾选框.setButtonTintList(ColorStateList.valueOf(颜色_霓虹主紫));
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
    应用实心按钮背景(按钮, 默认颜色, 按下颜色, 10);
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


  private LinearLayout.LayoutParams 创建顶部间距参数(int 顶部间距Dp) {
    LinearLayout.LayoutParams 参数 = new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT
    );
    参数.topMargin = 转像素(顶部间距Dp);
    return 参数;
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
