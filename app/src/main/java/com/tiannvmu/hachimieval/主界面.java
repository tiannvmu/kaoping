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

import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONTokener;

/**
 * 哈基米考评助手 v2.0 主界面：暗紫星空原生竖屏双场景控制区 + 内置桌面自适应 WebView。
 * 界面文案坚持通俗大白话，仅负责界面展示与状态机编排，所有网页操作统一委托给 {@link 考评脚本内核}。
 */
public class 主界面 extends Activity {

  // 桌面浏览器标识：促使校园 PC 端教务/学工系统完整渲染标准表格与入口按钮
  private static final String 桌面浏览器标识 =
      "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
          + "(KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36";

  // 单步自动流程总超时保护，防止校园网卡顿时无限等待
  private static final long 流程总超时毫秒 = 25_000L;

  // 多门课自动连评单轮安全上限，防范网页异常导致死循环
  private static final int 连评最大门数上限 = 30;

  // 配色常量：深星空暗紫主题
  private static final int 颜色_页面底色 = Color.parseColor("#120D21");

  private static final int 颜色_顶栏底色 = Color.parseColor("#1B142E");

  private static final int 颜色_卡片底色 = Color.parseColor("#251C3D");

  private static final int 颜色_卡片边框 = Color.parseColor("#3E3069");

  private static final int 颜色_深层面板 = Color.parseColor("#1B1430");

  private static final int 颜色_输入框底色 = Color.parseColor("#171029");

  private static final int 颜色_输入框边框 = Color.parseColor("#473775");

  private static final int 颜色_主按钮 = Color.parseColor("#8B5CF6");

  private static final int 颜色_主按钮按下 = Color.parseColor("#7C3AED");

  private static final int 颜色_标签边框亮 = Color.parseColor("#C4B5FD");

  private static final int 颜色_步骤二按钮 = Color.parseColor("#5B44B8");

  private static final int 颜色_步骤二按下 = Color.parseColor("#4B36A1");

  private static final int 颜色_绿按钮 = Color.parseColor("#10B981");

  private static final int 颜色_绿按钮按下 = Color.parseColor("#059669");

  private static final int 颜色_红按钮 = Color.parseColor("#EF4444");

  private static final int 颜色_红按钮按下 = Color.parseColor("#DC2626");

  private static final int 颜色_辅按钮 = Color.parseColor("#362A5E");

  private static final int 颜色_辅按钮按下 = Color.parseColor("#463778");

  private static final int 颜色_状态栏条 = Color.parseColor("#1D1633");

  private static final int 颜色_主文字 = Color.parseColor("#F5F3FF");

  private static final int 颜色_副文字 = Color.parseColor("#C4B5FD");

  private static final int 颜色_提示文字 = Color.parseColor("#9486C2");

  private enum 流程阶段 {
    空闲,
    等待登录页,
    等待登录跳转,
    导航至目标页,
    连评等待下一门
  }

  private 本地配置仓库 配置仓库;

  private Handler 主线程调度器;

  private ScrollView 折叠控制容器;

  private Button 折叠切换按钮;

  private Button 老师评教标签;

  private Button 辅导员打分标签;

  private EditText 学号输入框;

  private EditText 密码输入框;

  private Button 密码显隐按钮;

  private Button 去目标页按钮;

  private LinearLayout 停止连评条容器;

  private Button 更多设置切换按钮;

  private LinearLayout 更多设置容器;

  private EditText 网址输入框;

  private EditText 好评语输入框;

  private CheckBox 记住账密勾选框;

  private CheckBox 自动提交勾选框;

  private CheckBox 防全选一样勾选框;

  private LinearLayout 自动连评选项容器;

  private CheckBox 自动连评勾选框;

  private TextView 引导状态文本;

  private WebView 网页视图;

  private String 当前场景 = 本地配置仓库.场景_老师评教;

  private boolean 正在初始化界面 = true;

  private boolean 控制面板已展开 = true;

  private boolean 更多设置已展开 = false;

  private boolean 密码当前可见 = false;

  private 流程阶段 当前阶段 = 流程阶段.空闲;

  private int 当前任务序号 = 0;

  private long 流程截止时间戳 = 0L;

  private long 登录提交时间戳 = 0L;

  private boolean 连评运行中 = false;

  private boolean 连评已点开新课 = false;

  private int 连评已完成门数 = 0;

  private int 连评同页停留次数 = 0;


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
    更新默认引导文案();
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
    根容器.addView(构建引导提示条());
    根容器.addView(构建停止连评横条());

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
    顶栏.setPadding(转像素(12), 转像素(9), 转像素(10), 转像素(9));

    TextView 标题文本 = new TextView(this);
    标题文本.setText("🟣 哈基米考评助手 v2.0");
    标题文本.setTextColor(颜色_主文字);
    标题文本.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
    标题文本.setTypeface(Typeface.DEFAULT_BOLD);
    标题文本.setSingleLine(true);
    标题文本.setEllipsize(TextUtils.TruncateAt.END);
    顶栏.addView(标题文本, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

    折叠切换按钮 = 创建圆角按钮("收起", 颜色_辅按钮, 颜色_辅按钮按下, 12, 34);
    折叠切换按钮.setOnClickListener(视图 -> 切换控制面板折叠状态(!控制面板已展开));
    顶栏.addView(折叠切换按钮, 创建横向间距参数(ViewGroup.LayoutParams.WRAP_CONTENT, 转像素(34), 6, 0));

    Button 返回按钮 = 创建圆角按钮("返回", 颜色_辅按钮, 颜色_辅按钮按下, 12, 34);
    返回按钮.setOnClickListener(视图 -> {
      if (网页视图 != null && 网页视图.canGoBack()) {
        网页视图.goBack();
      } else {
        提示短消息("已经是第一页啦");
      }
    });
    顶栏.addView(返回按钮, 创建横向间距参数(ViewGroup.LayoutParams.WRAP_CONTENT, 转像素(34), 6, 0));

    Button 刷新按钮 = 创建圆角按钮("刷新", 颜色_辅按钮, 颜色_辅按钮按下, 12, 34);
    刷新按钮.setOnClickListener(视图 -> {
      中止当前流程(null);
      if (网页视图 != null) {
        网页视图.reload();
        更新引导提示("🔄 正在重新加载下方网页...");
      }
    });
    顶栏.addView(刷新按钮, 创建横向间距参数(ViewGroup.LayoutParams.WRAP_CONTENT, 转像素(34), 6, 0));

    return 顶栏;
  }


  private View 构建引导提示条() {
    // 常驻在折叠面板上方，即使收起操作区扩大网页视野，也能一眼看到下一步提示
    LinearLayout 外框 = new LinearLayout(this);
    外框.setBackgroundColor(颜色_顶栏底色);
    外框.setPadding(转像素(12), 0, 转像素(12), 转像素(8));

    引导状态文本 = new TextView(this);
    引导状态文本.setTextColor(颜色_副文字);
    引导状态文本.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
    引导状态文本.setLineSpacing(转像素(2), 1.0f);
    引导状态文本.setPadding(转像素(12), 转像素(7), 转像素(12), 转像素(7));
    引导状态文本.setBackground(创建圆角背景(颜色_状态栏条, 颜色_卡片边框, 10, 1));
    外框.addView(引导状态文本, new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT
    ));
    return 外框;
  }


  private View 构建停止连评横条() {
    // 平时隐藏，仅在自动连评多门课时亮出，收起面板也能随时一秒刹停
    停止连评条容器 = new LinearLayout(this);
    停止连评条容器.setBackgroundColor(颜色_顶栏底色);
    停止连评条容器.setPadding(转像素(12), 0, 转像素(12), 转像素(8));
    停止连评条容器.setVisibility(View.GONE);

    Button 停止按钮 = 创建圆角按钮("⏹ 停止连评", 颜色_红按钮, 颜色_红按钮按下, 13.5f, 38);
    停止按钮.setTypeface(Typeface.DEFAULT_BOLD);
    停止按钮.setOnClickListener(视图 -> 手动停止连评());
    停止连评条容器.addView(停止按钮, new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        转像素(38)
    ));
    return 停止连评条容器;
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

    // 1. 顶部双场景大标签切换栏
    LinearLayout 场景栏 = new LinearLayout(this);
    场景栏.setOrientation(LinearLayout.HORIZONTAL);
    场景栏.setPadding(转像素(4), 转像素(4), 转像素(4), 转像素(4));
    场景栏.setBackground(创建圆角背景(颜色_深层面板, 颜色_卡片边框, 12, 1));

    老师评教标签 = 创建场景标签按钮("🎓 给老师评教");
    老师评教标签.setOnClickListener(视图 -> 切换业务场景(本地配置仓库.场景_老师评教, true));
    场景栏.addView(老师评教标签, new LinearLayout.LayoutParams(0, 转像素(40), 1.0f));

    辅导员打分标签 = 创建场景标签按钮("🧑‍🏫 给辅导员打分");
    辅导员打分标签.setOnClickListener(视图 -> 切换业务场景(本地配置仓库.场景_辅导员打分, true));
    LinearLayout.LayoutParams 右标签参数 = new LinearLayout.LayoutParams(0, 转像素(40), 1.0f);
    右标签参数.leftMargin = 转像素(6);
    场景栏.addView(辅导员打分标签, 右标签参数);
    卡片.addView(场景栏);

    // 2. 学号 + 密码 + 显隐按钮
    LinearLayout 账密行 = new LinearLayout(this);
    账密行.setOrientation(LinearLayout.HORIZONTAL);
    账密行.setGravity(Gravity.CENTER_VERTICAL);
    LinearLayout.LayoutParams 账密行参数 = new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT
    );
    账密行参数.topMargin = 转像素(9);

    学号输入框 = 创建输入框("输入学号", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
    账密行.addView(学号输入框, new LinearLayout.LayoutParams(0, 转像素(42), 1.0f));

    密码输入框 = 创建输入框("输入密码", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
    LinearLayout.LayoutParams 密码参数 = new LinearLayout.LayoutParams(0, 转像素(42), 1.0f);
    密码参数.leftMargin = 转像素(8);
    账密行.addView(密码输入框, 密码参数);

    密码显隐按钮 = 创建圆角按钮("显", 颜色_辅按钮, 颜色_辅按钮按下, 12, 42);
    密码显隐按钮.setOnClickListener(视图 -> 切换密码可见状态());
    账密行.addView(密码显隐按钮, 创建横向间距参数(转像素(46), 转像素(42), 6, 0));
    卡片.addView(账密行, 账密行参数);

    // 3. 极简三步大圆角主操作区
    Button 自动登录按钮 = 创建圆角按钮("① 自动登录", 颜色_主按钮, 颜色_主按钮按下, 14.5f, 44);
    自动登录按钮.setTypeface(Typeface.DEFAULT_BOLD);
    自动登录按钮.setOnClickListener(视图 -> 点击自动登录());
    LinearLayout.LayoutParams 登录钮参数 = new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        转像素(44)
    );
    登录钮参数.topMargin = 转像素(9);
    卡片.addView(自动登录按钮, 登录钮参数);

    LinearLayout 二三步行 = new LinearLayout(this);
    二三步行.setOrientation(LinearLayout.HORIZONTAL);
    LinearLayout.LayoutParams 二三步参数 = new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT
    );
    二三步参数.topMargin = 转像素(8);

    去目标页按钮 = 创建圆角按钮("② 去评教页 / 打开下一门", 颜色_步骤二按钮, 颜色_步骤二按下, 13, 46);
    去目标页按钮.setTypeface(Typeface.DEFAULT_BOLD);
    去目标页按钮.setOnClickListener(视图 -> 点击去目标页());
    二三步行.addView(去目标页按钮, new LinearLayout.LayoutParams(0, 转像素(46), 1.05f));

    Button 一键填满分按钮 = 创建圆角按钮("③ 一键全填满分", 颜色_绿按钮, 颜色_绿按钮按下, 13.5f, 46);
    一键填满分按钮.setTypeface(Typeface.DEFAULT_BOLD);
    一键填满分按钮.setOnClickListener(视图 -> 点击一键全填满分());
    LinearLayout.LayoutParams 填充钮参数 = new LinearLayout.LayoutParams(0, 转像素(46), 1.0f);
    填充钮参数.leftMargin = 转像素(8);
    二三步行.addView(一键填满分按钮, 填充钮参数);
    卡片.addView(二三步行, 二三步参数);

    // 4. 默认折叠的「⚙️ 更多设置（一般不用改）」抽屉
    更多设置切换按钮 = 创建圆角按钮("⚙️ 更多设置（一般不用改） ▸", 颜色_深层面板, 颜色_辅按钮, 12.5f, 36);
    更多设置切换按钮.setTextColor(颜色_副文字);
    更多设置切换按钮.setOnClickListener(视图 -> 切换更多设置展开状态(!更多设置已展开));
    LinearLayout.LayoutParams 设置入口参数 = new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        转像素(36)
    );
    设置入口参数.topMargin = 转像素(8);
    卡片.addView(更多设置切换按钮, 设置入口参数);

    更多设置容器 = 构建更多设置抽屉();
    卡片.addView(更多设置容器);

    卡片外边距.addView(卡片);
    滚动壳.addView(卡片外边距);
    return 滚动壳;
  }


  private LinearLayout 构建更多设置抽屉() {
    LinearLayout 容器 = new LinearLayout(this);
    容器.setOrientation(LinearLayout.VERTICAL);
    容器.setPadding(转像素(10), 转像素(10), 转像素(10), 转像素(10));
    容器.setBackground(创建圆角背景(颜色_深层面板, 颜色_卡片边框, 12, 1));
    容器.setVisibility(View.GONE);
    LinearLayout.LayoutParams 容器参数 = new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT
    );
    容器参数.topMargin = 转像素(8);
    容器.setLayoutParams(容器参数);

    // 平台网址设置
    容器.addView(创建小节标签("学校平台网址（默认已填好，一般不用改）"));
    LinearLayout 网址行 = new LinearLayout(this);
    网址行.setOrientation(LinearLayout.HORIZONTAL);
    网址行.setGravity(Gravity.CENTER_VERTICAL);
    LinearLayout.LayoutParams 网址行参数 = new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT
    );
    网址行参数.topMargin = 转像素(4);

    网址输入框 = 创建输入框("学校平台网址", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
    网址行.addView(网址输入框, new LinearLayout.LayoutParams(0, 转像素(40), 1.0f));

    Button 恢复默认按钮 = 创建圆角按钮("恢复默认", 颜色_辅按钮, 颜色_辅按钮按下, 11.5f, 40);
    恢复默认按钮.setOnClickListener(视图 -> {
      网址输入框.setText(本地配置仓库.默认平台网址);
      保存当前表单配置();
      网页视图.loadUrl(本地配置仓库.默认平台网址);
      提示短消息("已恢复默认学校网址");
    });
    网址行.addView(恢复默认按钮, 创建横向间距参数(ViewGroup.LayoutParams.WRAP_CONTENT, 转像素(40), 6, 0));

    Button 打开网址按钮 = 创建圆角按钮("打开", 颜色_辅按钮, 颜色_辅按钮按下, 11.5f, 40);
    打开网址按钮.setOnClickListener(视图 -> {
      String 新网址 = 本地配置仓库.规范化网址(读取输入文本(网址输入框));
      网址输入框.setText(新网址);
      保存当前表单配置();
      网页视图.loadUrl(新网址);
      更新引导提示("🌐 正在打开设置好的学校平台网页...");
    });
    网址行.addView(打开网址按钮, 创建横向间距参数(ViewGroup.LayoutParams.WRAP_CONTENT, 转像素(40), 6, 0));
    容器.addView(网址行, 网址行参数);

    // 好评语设置
    TextView 评语标题 = 创建小节标签("自动填写的好评语（只填空白框，不覆盖自己写的内容）");
    LinearLayout.LayoutParams 评语标题参数 = new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT
    );
    评语标题参数.topMargin = 转像素(9);
    容器.addView(评语标题, 评语标题参数);

    好评语输入框 = 创建输入框("输入想自动填的好评语", InputType.TYPE_CLASS_TEXT);
    LinearLayout.LayoutParams 评语框参数 = new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        转像素(40)
    );
    评语框参数.topMargin = 转像素(4);
    容器.addView(好评语输入框, 评语框参数);

    // 开关 1：记住学号密码（取消勾选立即清除本机凭据）
    记住账密勾选框 = 创建勾选框("记住我的学号密码（仅存在本机）");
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
    容器.addView(记住账密勾选框, 创建顶部间距参数(8));

    // 开关 2：填完自动点提交
    自动提交勾选框 = 创建勾选框("填完自动帮我提交");
    自动提交勾选框.setOnCheckedChangeListener((按钮, 已勾选) -> {
      if (!正在初始化界面) {
        保存当前表单配置();
      }
    });
    容器.addView(自动提交勾选框, 创建顶部间距参数(4));
    容器.addView(创建开关说明文字("默认关闭更安心，填完后方便你滑下去先瞄一眼再交"));

    // 开关 3：防全选一样
    防全选一样勾选框 = 创建勾选框("防“全选一样”拦截（最后 1 题略降半档）");
    防全选一样勾选框.setOnCheckedChangeListener((按钮, 已勾选) -> {
      if (!正在初始化界面) {
        保存当前表单配置();
      }
    });
    容器.addView(防全选一样勾选框, 创建顶部间距参数(6));
    容器.addView(创建开关说明文字("如果学校提示不能所有项全选同一档，打开这个再点一键填就行！"));

    // 开关 4：评教多门课自动连评（仅老师评教模式显示）
    自动连评选项容器 = new LinearLayout(this);
    自动连评选项容器.setOrientation(LinearLayout.VERTICAL);
    自动连评勾选框 = 创建勾选框("评教多门课自动连评下一门");
    自动连评勾选框.setOnCheckedChangeListener((按钮, 已勾选) -> {
      if (!正在初始化界面) {
        保存当前表单配置();
      }
    });
    自动连评选项容器.addView(自动连评勾选框, 创建顶部间距参数(6));
    自动连评选项容器.addView(创建开关说明文字("开启后每门填完会自动提交并点开下一门，随时可点上方「停止连评」"));
    容器.addView(自动连评选项容器);

    // 底部反馈复制按钮（脱敏匿名结构诊断，零隐私）
    LinearLayout 反馈行 = new LinearLayout(this);
    反馈行.setOrientation(LinearLayout.HORIZONTAL);
    反馈行.setGravity(Gravity.CENTER_VERTICAL);
    LinearLayout.LayoutParams 反馈行参数 = new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT
    );
    反馈行参数.topMargin = 转像素(10);

    Button 反馈按钮 = 创建圆角按钮("📋 页面有异常？复制反馈信息", 颜色_辅按钮, 颜色_辅按钮按下, 11.5f, 36);
    反馈按钮.setTextColor(颜色_副文字);
    反馈按钮.setOnClickListener(视图 -> 复制脱敏反馈信息());
    反馈行.addView(反馈按钮, new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.WRAP_CONTENT,
        转像素(36)
    ));

    TextView 安心提示 = new TextView(this);
    安心提示.setText("遇验证码自动停手 · 不含隐私");
    安心提示.setTextColor(颜色_提示文字);
    安心提示.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
    安心提示.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
    LinearLayout.LayoutParams 安心参数 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
    安心参数.leftMargin = 转像素(6);
    反馈行.addView(安心提示, 安心参数);
    容器.addView(反馈行, 反馈行参数);

    return 容器;
  }


  private void 回填本地配置() {
    正在初始化界面 = true;
    当前场景 = 配置仓库.读取当前场景();
    网址输入框.setText(配置仓库.读取平台网址());
    记住账密勾选框.setChecked(配置仓库.读取是否记住账密());
    学号输入框.setText(配置仓库.读取学号());
    密码输入框.setText(配置仓库.读取密码());
    自动提交勾选框.setChecked(配置仓库.读取是否自动提交());
    防全选一样勾选框.setChecked(配置仓库.读取是否防全选一样());
    自动连评勾选框.setChecked(配置仓库.读取是否自动连评());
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
    String 规范新场景 = 本地配置仓库.场景_辅导员打分.equals(新场景)
        ? 本地配置仓库.场景_辅导员打分
        : 本地配置仓库.场景_老师评教;
    if (规范新场景.equals(当前场景)) {
      return;
    }

    // 切换前先保存旧场景对应的好评语与开关状态
    保存当前表单配置();
    中止当前流程(null);

    当前场景 = 规范新场景;
    配置仓库.保存当前场景(当前场景);
    好评语输入框.setText(配置仓库.读取场景评语(当前场景));
    刷新场景界面外观();

    if (用户主动切换) {
      更新默认引导文案();
    }
  }


  private void 刷新场景界面外观() {
    boolean 是老师评教 = 本地配置仓库.场景_老师评教.equals(当前场景);

    应用标签选中外观(老师评教标签, 是老师评教);
    应用标签选中外观(辅导员打分标签, !是老师评教);

    去目标页按钮.setText(是老师评教 ? "② 去评教页 / 打开下一门" : "② 去辅导员考评页");
    自动连评选项容器.setVisibility(是老师评教 ? View.VISIBLE : View.GONE);
  }


  private void 应用标签选中外观(Button 标签按钮, boolean 已选中) {
    if (已选中) {
      标签按钮.setBackground(创建圆角背景(颜色_主按钮, 颜色_标签边框亮, 9, 1));
      标签按钮.setTextColor(颜色_主文字);
      标签按钮.setTypeface(Typeface.DEFAULT_BOLD);
    } else {
      标签按钮.setBackground(创建圆角背景(Color.TRANSPARENT, 0, 9, 0));
      标签按钮.setTextColor(颜色_提示文字);
      标签按钮.setTypeface(Typeface.DEFAULT);
    }
  }


  private void 更新默认引导文案() {
    if (本地配置仓库.场景_老师评教.equals(当前场景)) {
      更新引导提示("💡 用起来超简单：① 输学号密码点登录 → ② 点“去评教页” → ③ 点“一键全填满分”就行啦！");
    } else {
      更新引导提示("💡 用起来超简单：① 输学号密码点登录 → ② 点“去辅导员考评页” → ③ 点“一键全填满分”就行啦！");
    }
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
          // 留出 350ms 等待青果登录页初始化验证码开关等页面状态
          主线程调度器.postDelayed(() -> 尝试执行自动登录(捕获序号), 350L);
        } else if (当前阶段 == 流程阶段.等待登录跳转) {
          主线程调度器.postDelayed(() -> 检查登录跳转结果(捕获序号), 550L);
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
          中止当前流程("⚠️ 网页没打开（" + 错误说明 + "），检查一下校园网或点右上角「刷新」试试～");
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
            .setTitle("学校网页提示")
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
            .setTitle("学校网页确认")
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
  }


  private void 点击自动登录() {
    String 网址 = 本地配置仓库.规范化网址(读取输入文本(网址输入框));
    String 学号 = 读取输入文本(学号输入框).trim();
    String 密码 = 读取输入文本(密码输入框);

    if (学号.isEmpty() || 密码.isEmpty()) {
      更新引导提示("😊 先在上面填好学号和密码，再点「① 自动登录」哦！");
      提示短消息("请先输入学号和密码");
      return;
    }

    网址输入框.setText(网址);
    保存当前表单配置();
    切换更多设置展开状态(false);

    int 新序号 = 开始新流程(流程阶段.等待登录页);
    更新引导提示("🔑 正在帮你填学号密码并尝试登录，稍等两秒...");

    String 当前网址 = 网页视图.getUrl();
    if (当前网址 != null && 当前网址.startsWith(网址)) {
      主线程调度器.postDelayed(() -> 尝试执行自动登录(新序号), 180L);
    } else {
      网页视图.loadUrl(网址);
      // 兜底触发：防范部分老旧页面不及时派发 onPageFinished
      主线程调度器.postDelayed(() -> {
        if (任务有效(新序号) && 当前阶段 == 流程阶段.等待登录页) {
          尝试执行自动登录(新序号);
        }
      }, 2400L);
    }
  }


  private void 点击去目标页() {
    保存当前表单配置();
    切换更多设置展开状态(false);
    int 新序号 = 开始新流程(流程阶段.导航至目标页);

    if (本地配置仓库.场景_老师评教.equals(当前场景)) {
      更新引导提示("🧭 正在帮你进「教学评价」并打开待评课程...");
    } else {
      更新引导提示("🧭 正在帮你找「辅导员考评」入口...");
    }
    推进导航步骤(新序号);
  }


  private void 点击一键全填满分() {
    保存当前表单配置();
    切换更多设置展开状态(false);
    中止当前流程(null);

    boolean 需开启连评 = 本地配置仓库.场景_老师评教.equals(当前场景) && 自动连评勾选框.isChecked();
    if (需开启连评) {
      连评运行中 = true;
      连评已完成门数 = 0;
      连评已点开新课 = false;
      连评同页停留次数 = 0;
      刷新连评条可见性();
    }

    int 序号 = 当前任务序号;
    更新引导提示("✨ 正在一键全填满分，一秒就好...");
    执行一键全填满分(序号);
  }


  private void 手动停止连评() {
    int 已完成 = 连评已完成门数;
    中止当前流程(已完成 > 0
        ? ("⏹ 已停止自动连评（刚刚一共帮你完成了 " + 已完成 + " 门课）～")
        : "⏹ 已停止自动连评，你可以随时手动操作哦～");
    提示短消息("已停止自动连评");
  }


  private void 复制脱敏反馈信息() {
    if (网页视图 == null) {
      return;
    }
    String 脚本 = 考评脚本内核.生成匿名诊断脚本();
    网页视图.evaluateJavascript(脚本, 原始值 -> {
      String 诊断正文 = 拆包Js返回字符串(原始值);
      if (诊断正文 == null || 诊断正文.trim().isEmpty()) {
        提示短消息("暂时还没读到网页结构，请等网页加载完再试");
        return;
      }
      ClipboardManager 剪贴板 = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
      if (剪贴板 != null) {
        剪贴板.setPrimaryClip(ClipData.newPlainText("哈基米脱敏反馈信息", 诊断正文));
        更新引导提示("📋 已复制脱敏页面信息到剪贴板（不含学号、密码和个人姓名），直接发给作者排查就行！");
        提示短消息("已复制脱敏反馈信息");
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
      String 下一步按钮名 = 本地配置仓库.场景_老师评教.equals(当前场景)
          ? "「② 去评教页 / 打开下一门」"
          : "「② 去辅导员考评页」";

      if ("需要验证码".equals(状态)) {
        中止当前流程("🔐 页面出现了验证码哦～请在下面网页里自己输完验证码再点登录，登进去后点" + 下一步按钮名 + "就行！");
        return;
      }

      if ("已提交".equals(状态)) {
        当前阶段 = 流程阶段.等待登录跳转;
        登录提交时间戳 = SystemClock.elapsedRealtime();
        更新引导提示("✅ 学号密码填好并点登录啦，正在等学校主页打开...");
        // 双保险：若登录后通过局部跳转未触发主网页刷新，也由定时轮询确认是否登进去了
        主线程调度器.postDelayed(() -> {
          if (任务有效(任务序号) && 当前阶段 == 流程阶段.等待登录跳转) {
            检查登录跳转结果(任务序号);
          }
        }, 1600L);
        return;
      }

      if ("非登录页".equals(状态)) {
        中止当前流程("🟢 看起来已经登录过啦！直接点" + 下一步按钮名 + "继续就行～");
        return;
      }

      主线程调度器.postDelayed(() -> 尝试执行自动登录(任务序号), 1000L);
    });
  }


  private void 检查登录跳转结果(final int 任务序号) {
    if (!任务有效(任务序号) || 当前阶段 != 流程阶段.等待登录跳转) {
      return;
    }
    if (检查并处理超时(任务序号)) {
      return;
    }

    String 检查脚本 = 考评脚本内核.生成导航脚本(当前场景);
    网页视图.evaluateJavascript(检查脚本, 原始值 -> {
      if (!任务有效(任务序号) || 当前阶段 != 流程阶段.等待登录跳转) {
        return;
      }
      JSONObject 结果 = 解析Js返回Json(原始值);
      if (结果 == null) {
        主线程调度器.postDelayed(() -> 检查登录跳转结果(任务序号), 1000L);
        return;
      }

      String 状态 = 结果.optString("状态", "");
      if ("在登录页".equals(状态)) {
        long 距提交毫秒 = SystemClock.elapsedRealtime() - 登录提交时间戳;
        if (登录提交时间戳 > 0L && 距提交毫秒 < 4500L) {
          主线程调度器.postDelayed(() -> 检查登录跳转结果(任务序号), 1000L);
        } else {
          中止当前流程("⚠️ 网页还停在登录页，请检查学号密码有没有输错，或者看看下方有没有提示验证码哦～");
        }
        return;
      }

      if ("已在评教页".equals(状态) || "已在考评页".equals(状态)) {
        中止当前流程("🎯 登录成功且已经打开打分表啦！直接点绿色的「③ 一键全填满分」就行～");
        return;
      }

      if ("全部评完".equals(状态)) {
        中止当前流程("🎉 登录成功！你的所有待评课程都已经评完啦～");
        return;
      }

      // 已经成功离开登录页：把节奏交给第②步或直接顺滑提示
      if ("已点主控".equals(状态)
          || "已点教学评价".equals(状态)
          || "已点辅导员考评".equals(状态)
          || "已点课程评价".equals(状态)) {
        当前阶段 = 流程阶段.导航至目标页;
        更新引导提示("✅ 登录成功啦！顺手帮你打开页面中，请稍等...");
        主线程调度器.postDelayed(() -> 推进导航步骤(任务序号), 1300L);
        return;
      }

      String 下一步按钮名 = 本地配置仓库.场景_老师评教.equals(当前场景)
          ? "「② 去评教页 / 打开下一门」"
          : "「② 去辅导员考评页」";
      中止当前流程("✅ 登录成功啦！现在点" + 下一步按钮名 + "就能进去打分咯～");
    });
  }


  private void 推进导航步骤(final int 任务序号) {
    if (!任务有效(任务序号) || 当前阶段 != 流程阶段.导航至目标页) {
      return;
    }
    if (检查并处理超时(任务序号)) {
      return;
    }

    String 导航脚本 = 考评脚本内核.生成导航脚本(当前场景);
    网页视图.evaluateJavascript(导航脚本, 原始值 -> {
      if (!任务有效(任务序号) || 当前阶段 != 流程阶段.导航至目标页) {
        return;
      }
      JSONObject 结果 = 解析Js返回Json(原始值);
      if (结果 == null) {
        主线程调度器.postDelayed(() -> 推进导航步骤(任务序号), 1200L);
        return;
      }

      String 状态 = 结果.optString("状态", "");
      String 消息 = 结果.optString("消息", "");

      if ("已在评教页".equals(状态) || "已在考评页".equals(状态)) {
        中止当前流程("🎯 已经打开打分表啦！现在点绿色的「③ 一键全填满分」就能秒填好～");
        return;
      }

      if ("全部评完".equals(状态)) {
        中止当前流程("🎉 全部课程都评完啦！没有剩下的待评课程咯～");
        return;
      }

      if ("已点课程评价".equals(状态)
          || "已点教学评价".equals(状态)
          || "已点辅导员考评".equals(状态)
          || "已点主控".equals(状态)) {
        更新引导提示("🧭 " + 消息);
        主线程调度器.postDelayed(() -> 推进导航步骤(任务序号), 1350L);
        return;
      }

      if ("在登录页".equals(状态)) {
        中止当前流程("🔑 现在还在登录页哦，先点上面的「① 自动登录」登进去吧～");
        return;
      }

      更新引导提示("⏳ " + 消息);
      主线程调度器.postDelayed(() -> 推进导航步骤(任务序号), 1200L);
    });
  }


  private void 执行一键全填满分(final int 任务序号) {
    if (网页视图 == null) {
      return;
    }
    boolean 实际自动提交 = 自动提交勾选框.isChecked() || 连评运行中;
    boolean 开启防全选一样 = 防全选一样勾选框.isChecked();
    String 当前评语 = 读取输入文本(好评语输入框);
    if (当前评语.trim().isEmpty()) {
      当前评语 = 配置仓库.读取场景评语(当前场景);
    }

    String 填充脚本 = 考评脚本内核.生成一键最优填充脚本(实际自动提交, 当前评语, 开启防全选一样);
    网页视图.evaluateJavascript(填充脚本, 原始值 -> {
      if (任务序号 != 当前任务序号) {
        return;
      }
      JSONObject 结果 = 解析Js返回Json(原始值);
      if (结果 == null) {
        中止当前流程("⚠️ 没读到当前页面内容，确认已经打开具体打分表后再点一次试试～");
        return;
      }

      int 数字框 = 结果.optInt("填充数字框", 0);
      int 下拉框 = 结果.optInt("填充下拉框", 0);
      int 单选组 = 结果.optInt("填充单选组", 0);
      int 评语数 = 结果.optInt("填充评语", 0);
      int 微调数 = 结果.optInt("防同档微调数", 0);
      boolean 已自动提交 = 结果.optBoolean("已触发保存", false);
      String 提交按钮文案 = 结果.optString("保存按钮文案", "提交");
      int 总计 = 数字框 + 下拉框 + 单选组 + 评语数;

      if (总计 == 0) {
        String 按钮名 = 本地配置仓库.场景_老师评教.equals(当前场景)
            ? "「② 去评教页 / 打开下一门」"
            : "「② 去辅导员考评页」";
        中止当前流程("🤔 这页还没看到要打分的题目哦～先点" + 按钮名 + "打开具体打分表，再点「③ 一键全填满分」！");
        return;
      }

      String 明细文本 = 拼接填充明细(数字框, 下拉框, 单选组, 评语数);
      String 微调文案 = 拼接微调说明(微调数, 结果.optJSONArray("微调说明"));

      if (连评运行中) {
        if (!已自动提交) {
          中止当前流程("🎉 已经全部填好啦（" + 明细文本 + "）" + 微调文案
              + "！但没自动找到提交按钮，先暂停连评，请你滑下去自己点一下【提交】吧～");
          return;
        }
        连评已完成门数++;
        if (连评已完成门数 >= 连评最大门数上限) {
          中止当前流程("🎉 已连续帮你完成 " + 连评已完成门数 + " 门课，达到单轮安全上限先停手休息一下～");
          return;
        }
        当前阶段 = 流程阶段.连评等待下一门;
        连评已点开新课 = false;
        连评同页停留次数 = 0;
        流程截止时间戳 = SystemClock.elapsedRealtime() + 流程总超时毫秒;
        更新引导提示("✅ 第 " + 连评已完成门数 + " 门已填完并点【" + 提交按钮文案 + "】" + 微调文案
            + "，2 秒后自动帮你打开下一门...");
        final int 捕获序号 = 当前任务序号;
        主线程调度器.postDelayed(() -> 推进连评下一门(捕获序号), 2200L);
        return;
      }

      if (已自动提交) {
        更新引导提示("🎉 已经全部填好并帮你点【" + 提交按钮文案 + "】啦！（" + 明细文本 + "）" + 微调文案);
      } else if (实际自动提交) {
        更新引导提示("🎉 已经全部填好啦（" + 明细文本 + "）" + 微调文案
            + "！没自动找到提交按钮，滑下去自己点一下网页最下面的【提交】就行～");
      } else {
        更新引导提示("🎉 已经全部填好啦（" + 明细文本 + "）" + 微调文案
            + "！滑下去瞄一眼没问题，就点网页最下面的【提交】吧～");
      }
    });
  }


  private void 推进连评下一门(final int 任务序号) {
    if (!任务有效(任务序号) || !连评运行中 || 当前阶段 != 流程阶段.连评等待下一门) {
      return;
    }
    if (检查并处理超时(任务序号)) {
      return;
    }

    String 导航脚本 = 考评脚本内核.生成导航脚本(本地配置仓库.场景_老师评教);
    网页视图.evaluateJavascript(导航脚本, 原始值 -> {
      if (!任务有效(任务序号) || !连评运行中 || 当前阶段 != 流程阶段.连评等待下一门) {
        return;
      }
      JSONObject 结果 = 解析Js返回Json(原始值);
      if (结果 == null) {
        主线程调度器.postDelayed(() -> 推进连评下一门(任务序号), 1500L);
        return;
      }

      String 状态 = 结果.optString("状态", "");
      String 消息 = 结果.optString("消息", "");

      if ("全部评完".equals(状态)) {
        int 总门数 = 连评已完成门数;
        中止当前流程("🥳 太棒啦！一共连续完成 " + 总门数 + " 门课，全部课程都评完咯～");
        return;
      }

      if ("已点课程评价".equals(状态)) {
        连评已点开新课 = true;
        连评同页停留次数 = 0;
        流程截止时间戳 = SystemClock.elapsedRealtime() + 流程总超时毫秒;
        更新引导提示("📖 " + 消息);
        主线程调度器.postDelayed(() -> 推进连评下一门(任务序号), 1600L);
        return;
      }

      if ("已在评教页".equals(状态)) {
        if (连评已点开新课) {
          更新引导提示("✨ 下一门评教表打开啦，正在自动填满分...");
          主线程调度器.postDelayed(() -> {
            if (任务有效(任务序号) && 连评运行中) {
              执行一键全填满分(任务序号);
            }
          }, 600L);
          return;
        }
        // 刚点提交可能学校网页弹出了确认弹窗，耐心等待同学点确认或网页跳回列表
        连评同页停留次数++;
        if (连评同页停留次数 >= 6) {
          中止当前流程("⏸ 网页还停在上一门课里，已先暂停连评～看看下面有没有弹窗提示，处理完再点「②」或「③」就行！");
          return;
        }
        更新引导提示("⏳ 正在等上一门提交完成返回课程列表（若有弹窗请点确定）...");
        主线程调度器.postDelayed(() -> 推进连评下一门(任务序号), 1600L);
        return;
      }

      if ("已点教学评价".equals(状态) || "已点主控".equals(状态)) {
        更新引导提示("🧭 " + 消息);
        主线程调度器.postDelayed(() -> 推进连评下一门(任务序号), 1500L);
        return;
      }

      if ("在登录页".equals(状态)) {
        中止当前流程("🔐 登录状态过期回到登录页啦，先暂停连评，点「① 自动登录」重新登录吧～");
        return;
      }

      主线程调度器.postDelayed(() -> 推进连评下一门(任务序号), 1500L);
    });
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
      缓冲.append(下拉框).append(" 个下拉选框");
    }
    if (评语数 > 0) {
      if (缓冲.length() > 0) {
        缓冲.append("、");
      }
      缓冲.append(评语数).append(" 个好评语");
    }
    return 缓冲.toString();
  }


  private String 拼接微调说明(int 微调数, JSONArray 说明数组) {
    if (微调数 <= 0 || 说明数组 == null || 说明数组.length() == 0) {
      return "";
    }
    StringBuilder 缓冲 = new StringBuilder("；防全选一样已微调：");
    for (int 序号 = 0; 序号 < 说明数组.length(); 序号++) {
      if (序号 > 0) {
        缓冲.append("，");
      }
      缓冲.append(说明数组.optString(序号, ""));
    }
    return 缓冲.toString();
  }


  private int 开始新流程(流程阶段 新阶段) {
    当前任务序号++;
    当前阶段 = 新阶段;
    连评运行中 = false;
    连评已点开新课 = false;
    连评同页停留次数 = 0;
    刷新连评条可见性();
    流程截止时间戳 = SystemClock.elapsedRealtime() + 流程总超时毫秒;
    登录提交时间戳 = 0L;
    return 当前任务序号;
  }


  private void 中止当前流程(String 提示文案) {
    当前任务序号++;
    当前阶段 = 流程阶段.空闲;
    连评运行中 = false;
    连评已点开新课 = false;
    连评同页停留次数 = 0;
    刷新连评条可见性();
    if (提示文案 != null) {
      更新引导提示(提示文案);
    }
  }


  private void 刷新连评条可见性() {
    if (停止连评条容器 != null) {
      停止连评条容器.setVisibility(连评运行中 ? View.VISIBLE : View.GONE);
    }
  }


  private boolean 任务有效(int 任务序号) {
    return 网页视图 != null && !isFinishing() && !isDestroyed() && 任务序号 == 当前任务序号;
  }


  private boolean 检查并处理超时(int 任务序号) {
    if (SystemClock.elapsedRealtime() > 流程截止时间戳) {
      中止当前流程("⏰ 学校网页半天没响应，先自动停手啦～你在下面手动点开打分表后，直接点「③ 一键全填满分」就行！");
      return true;
    }
    return !任务有效(任务序号);
  }


  private void 切换控制面板折叠状态(boolean 展开) {
    控制面板已展开 = 展开;
    折叠控制容器.setVisibility(展开 ? View.VISIBLE : View.GONE);
    折叠切换按钮.setText(展开 ? "收起" : "展开");
  }


  private void 切换更多设置展开状态(boolean 展开) {
    更多设置已展开 = 展开;
    更多设置容器.setVisibility(展开 ? View.VISIBLE : View.GONE);
    更多设置切换按钮.setText(展开 ? "⚙️ 更多设置（一般不用改） ▾" : "⚙️ 更多设置（一般不用改） ▸");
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


  private void 更新引导提示(String 文本) {
    if (引导状态文本 != null) {
      引导状态文本.setText(文本);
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


  private Button 创建场景标签按钮(String 文案) {
    Button 标签按钮 = new Button(this);
    标签按钮.setText(文案);
    标签按钮.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
    标签按钮.setAllCaps(false);
    标签按钮.setMinHeight(转像素(40));
    标签按钮.setMinimumHeight(转像素(40));
    标签按钮.setMinWidth(0);
    标签按钮.setMinimumWidth(0);
    标签按钮.setPadding(转像素(8), 0, 转像素(8), 0);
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
    说明.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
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
