package com.tiannvmu.hachimieval;

import java.net.URI;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 全自动通关核心规则引擎：集中承载双端口隔离迁移、单飞防并发协调、智能弹窗分类、
 * 菜单冷却限流、空列表稳定确认与防死循环熔断逻辑。
 * 刻意不依赖任何 Android 类，确保全部关键决策都能在 JVM 与 Node.js 自动化测试中直接验证。
 */
public final class 全自动规则引擎 {

  // 场景标识常量，与本地配置仓库和脚本内核保持一致
  public static final String 场景_老师评教 = "teacher";

  public static final String 场景_辅导员打分 = "counselor";

  // 校园双独立入口：6062 为教务任课老师评教，6063 为学工辅导员考评，避免混用端口进错系统
  public static final String 默认评教入口网址 = "http://123.184.7.2:6062/";

  public static final String 默认辅导员入口网址 = "http://123.184.7.2:6063/";

  // 单轮全自动最大完成条数上限，防范异常网页触发无限循环
  public static final int 默认最大完成上限 = 30;

  // 同一张打分表指纹最多尝试 2 次（首轮填报 + 遇“不能全选一样”触发 1 次自愈微调）
  public static final int 同指纹最大尝试次数 = 2;

  // 连续多轮扫描既未出现业务进展也未切换页面时的停机阈值
  public static final int 连续无进展最大次数 = 8;

  // 同一菜单目标冷却时长，避免左侧常驻菜单频繁点击冲断右侧慢加载 iframe
  public static final long 菜单点击冷却毫秒 = 4_500L;

  // 同一菜单目标在无实质进展期间的累计点击上限
  public static final int 同菜单最大点击次数 = 2;

  // 无实质进展期间所有菜单点击总上限，防止主控/父菜单之间来回乒乓死循环
  public static final int 连续菜单点击总上限 = 6;

  // 空列表稳定确认门槛：无明确空态文案需连查 3 次，有明确空态文案需连查 2 次
  public static final int 空列表普通确认次数 = 3;

  public static final int 空列表明确文案确认次数 = 2;

  private static final String 默认校园主机 = "123.184.7.2";

  // 高危非评教确认词：即便是确认框也绝不盲目放行，交回人工决定
  private static final String[] 高危确认关键词 = {
      "删除", "清空", "注销", "重置密码", "退选", "退课", "退出登录"
  };

  // “不能全选同一档”类平台防刷拦截词：全自动模式可触发 1 次自动末题微调自愈
  private static final String[] 全选一样关键词 = {
      "不能全选", "不能全部", "全部相同", "完全相同", "不能相同", "选项相同",
      "相同选项", "同一选项", "同一等级", "同一档", "全部一致", "不能一致",
      "分值相同", "分数相同", "不能同分", "同分", "过于雷同", "雷同",
      "不能都选", "不可全选", "不能一样", "全部一样"
  };

  // 精准错误与拦截关键词：严格收紧，移除宽泛“有误/请填写”以防误杀“请核对是否有误，确认提交吗？”
  private static final String[] 精准错误拦截关键词 = {
      "密码错误", "密码有误", "账号或密码", "用户名或密码", "账号有误", "用户名有误",
      "账号不存在", "用户不存在", "验证码错误", "验证码有误", "请输入验证码", "验证码不正确",
      "已锁定", "账号锁定", "登录失败", "登录超时", "未登录", "会话过期", "登录已过期",
      "无权限", "没有权限", "不在评价时间", "评价未开放", "考评未开放", "评教未开放",
      "已关闭", "未开放", "提交失败", "保存失败", "操作失败", "系统异常", "服务器异常",
      "不能为空", "尚未填写", "未填写", "还有未填", "还有未选", "存在未填", "漏填", "未选完",
      "请先填写", "请填写完整", "请填写评语", "请完善", "必答题未", "必填项未",
      "分值超出", "不能大于", "不能小于", "格式不正确", "格式有误", "输入有误", "填写有误"
  };

  // 提交或保存成功回执关键词：命中后记录本门完成并推进后续步骤
  private static final String[] 成功提示关键词 = {
      "保存成功", "提交成功", "评价成功", "评教成功", "考评成功", "打分成功",
      "操作成功", "已完成评价", "已完成评教", "已完成考评", "已提交成功",
      "感谢您的评价", "感谢评价", "感谢参与"
  };

  // 正向提交/保存二次确认词：全自动模式自动确认，免去学生反复手点确认窗
  private static final String[] 正向确认关键词 = {
      "确认提交", "确定提交", "是否提交", "确定要提交", "确认要提交", "确认是否提交",
      "确认保存", "确定保存", "是否保存", "确定要保存", "确认要保存",
      "提交后不可修改", "提交后不能修改", "提交后将无法修改", "不可更改",
      "无法修改", "是否继续", "继续评价", "继续评教", "确定评价", "确认评价"
  };


  /**
   * 全自动模式运行中遇到网页 alert / confirm 时的处理指令。
   */
  public enum 弹窗动作 {
    自动确认并继续,
    自动确认并推进完成,
    自动确认并微调重试,
    自动关闭并停止报错,
    交由人工弹窗
  }


  /**
   * 菜单点击限流决策结果：防止重复点左侧菜单打断右侧慢加载 iframe 或陷入无限菜单循环。
   */
  public enum 菜单点击许可 {
    允许点击,
    冷却等待中,
    达到点击上限
  }


  /**
   * 弹窗判定结果：显式声明对 confirm 弹窗应调 cancel 还是 confirm，杜绝误点确定强交。
   */
  public static final class 弹窗判定结果 {

    public final 弹窗动作 动作;

    // 针对 confirm：仅正向提交/成功回执为 false（调 confirm）；警告/报错/全选一样强制为 true（调 cancel）
    public final boolean 确认框应取消;

    public final String 原因说明;


    public 弹窗判定结果(弹窗动作 动作, boolean 确认框应取消, String 原因说明) {
      this.动作 = 动作;
      this.确认框应取消 = 确认框应取消;
      this.原因说明 = 原因说明 == null ? "" : 原因说明;
    }
  }


  /**
   * 严格单飞任务协调器：用 (runId, stepSeq, inFlight) 锁死并发 JS 调用与竞态重入，
   * 防止 onPageFinished 与兜底定时器同时触发双发登录或轮询倍增。
   */
  public static final class 单飞任务协调器 {

    private long 当前运行号 = 0L;

    private long 当前步序号 = 0L;

    private boolean 调用进行中 = false;


    public long 开启新运行() {
      当前运行号++;
      当前步序号++;
      调用进行中 = false;
      return 当前运行号;
    }


    public void 停止当前运行() {
      当前运行号++;
      当前步序号++;
      调用进行中 = false;
    }


    public long 获取当前运行号() {
      return 当前运行号;
    }


    public boolean 是否调用进行中() {
      return 调用进行中;
    }


    /**
     * 尝试申请一次异步脚本执行的独占令牌，返回 -1 表示运行号已失效或已有调用在飞。
     */
    public long 尝试申请单飞令牌(long 期望运行号) {
      if (期望运行号 != 当前运行号 || 调用进行中) {
        return -1L;
      }
      调用进行中 = true;
      当前步序号++;
      return 当前步序号;
    }


    /**
     * 异步回调到达时核对令牌并释放单飞锁；返回 false 表示过期/被取消回调，调用方必须直接丢弃。
     */
    public boolean 校验并释放单飞令牌(long 期望运行号, long 期望步序号) {
      if (期望运行号 != 当前运行号 || 期望步序号 != 当前步序号) {
        return false;
      }
      调用进行中 = false;
      return true;
    }


    /**
     * 当持有在飞 evaluateJavascript 的弹出子 WebView 被 window.close() 销毁而吞掉回调时，
     * 强制解除当前在飞锁并递增步序号（使任何随后姗姗来迟的旧回调自动作废）。
     */
    public boolean 强制释放当前在飞调用(long 期望运行号) {
      if (期望运行号 != 当前运行号 || !调用进行中) {
        return false;
      }
      当前步序号++;
      调用进行中 = false;
      return true;
    }


    /**
     * 供在飞回调看门狗使用：仅当运行号与卡死步序号完全匹配时才释放锁，绝不误伤后续新调用。
     */
    public boolean 强制释放指定在飞步(long 期望运行号, long 期望步序号) {
      if (期望运行号 != 当前运行号 || 期望步序号 != 当前步序号 || !调用进行中) {
        return false;
      }
      当前步序号++;
      调用进行中 = false;
      return true;
    }
  }


  /**
   * 全自动防死循环与防假通关熔断器：集中跟踪完成计数、同表尝试次数、自愈配额、
   * 已成功指纹、空列表稳定确认计数、菜单冷却限流与总无进展次数。
   */
  public static final class 全自动熔断器 {

    private final int 最大完成上限;

    private final Set<String> 已成功提交指纹集 = new HashSet<>();

    private final Map<String, Long> 菜单上次点击时间表 = new HashMap<>();

    private final Map<String, Integer> 菜单累计点击次数表 = new HashMap<>();

    private int 连续菜单点击总数 = 0;

    private int 已完成门数 = 0;

    private String 最近尝试指纹 = "";

    private int 同指纹尝试次数 = 0;

    private boolean 本指纹已触发自愈 = false;

    private int 连续无进展次数 = 0;

    private int 空列表连续确认次数 = 0;

    private int 同旧表留驻次数 = 0;

    private boolean 曾见过待评列表 = false;


    public 全自动熔断器() {
      this(默认最大完成上限);
    }


    public 全自动熔断器(int 最大完成上限) {
      this.最大完成上限 = Math.max(1, 最大完成上限);
    }


    public void 全部重置() {
      已成功提交指纹集.clear();
      菜单上次点击时间表.clear();
      菜单累计点击次数表.clear();
      连续菜单点击总数 = 0;
      已完成门数 = 0;
      最近尝试指纹 = "";
      同指纹尝试次数 = 0;
      本指纹已触发自愈 = false;
      连续无进展次数 = 0;
      空列表连续确认次数 = 0;
      同旧表留驻次数 = 0;
      曾见过待评列表 = false;
    }


    public void 标记见过待评列表() {
      曾见过待评列表 = true;
    }


    public boolean 是否曾见过待评列表() {
      return 曾见过待评列表;
    }


    public boolean 是否已成功提交过(String 表单指纹) {
      String 规范指纹 = 规范化指纹(表单指纹);
      return !规范指纹.isEmpty() && 已成功提交指纹集.contains(规范指纹);
    }


    /**
     * 仅在发生真实业务推进（登录成功、打开新课程表单、提交成功 1 项）时调用，
     * 重置无进展计数与菜单限流，绝不在点击普通菜单时误重置。
     */
    public void 记录实质进展() {
      连续无进展次数 = 0;
      空列表连续确认次数 = 0;
      同旧表留驻次数 = 0;
      菜单上次点击时间表.clear();
      菜单累计点击次数表.clear();
      连续菜单点击总数 = 0;
    }


    /**
     * 评估指定菜单目标此刻是否允许点击：冷却期内禁止重复点，超限直接触发防死循环熔断。
     */
    public 菜单点击许可 评估菜单点击许可(String 菜单目标键, long 当前毫秒) {
      String 规范键 = 规范化指纹(菜单目标键);
      if (规范键.isEmpty()) {
        规范键 = "menu_unknown";
      }
      int 已点次数 = 菜单累计点击次数表.containsKey(规范键) ? 菜单累计点击次数表.get(规范键) : 0;
      if (已点次数 >= 同菜单最大点击次数 || 连续菜单点击总数 >= 连续菜单点击总上限) {
        return 菜单点击许可.达到点击上限;
      }
      Long 上次时间 = 菜单上次点击时间表.get(规范键);
      if (上次时间 != null && (当前毫秒 - 上次时间) < 菜单点击冷却毫秒) {
        return 菜单点击许可.冷却等待中;
      }
      return 菜单点击许可.允许点击;
    }


    /**
     * 在真实完成一次菜单点击后登记冷却时间戳与累计次数。
     */
    public void 登记菜单已点击(String 菜单目标键, long 当前毫秒) {
      String 规范键 = 规范化指纹(菜单目标键);
      if (规范键.isEmpty()) {
        规范键 = "menu_unknown";
      }
      int 已点次数 = 菜单累计点击次数表.containsKey(规范键) ? 菜单累计点击次数表.get(规范键) : 0;
      菜单累计点击次数表.put(规范键, 已点次数 + 1);
      菜单上次点击时间表.put(规范键, 当前毫秒);
      连续菜单点击总数++;
    }


    /**
     * 汇总当前仍处于冷却期或已达上限、本轮扫描应禁止点击的菜单键集合（供脚本跳过防冲断 iframe）。
     */
    public Set<String> 获取本轮屏蔽菜单键集(long 当前毫秒) {
      Set<String> 屏蔽集 = new HashSet<>();
      for (Map.Entry<String, Integer> 项 : 菜单累计点击次数表.entrySet()) {
        String 键 = 项.getKey();
        int 次数 = 项.getValue();
        Long 上次时间 = 菜单上次点击时间表.get(键);
        boolean 在冷却中 = 上次时间 != null && (当前毫秒 - 上次时间) < 菜单点击冷却毫秒;
        if (次数 >= 同菜单最大点击次数 || 在冷却中 || 连续菜单点击总数 >= 连续菜单点击总上限) {
          屏蔽集.add(键);
        }
      }
      return 屏蔽集;
    }


    /**
     * 在准备填写并提交某张表单前调用，返回 false 代表触发同表防死循环熔断。
     */
    public boolean 允许尝试填表(String 表单指纹) {
      if (已完成门数 >= 最大完成上限) {
        return false;
      }
      String 规范指纹 = 规范化指纹(表单指纹);
      if (规范指纹.isEmpty()) {
        规范指纹 = "default_form";
      }
      空列表连续确认次数 = 0;
      if (规范指纹.equals(最近尝试指纹)) {
        同指纹尝试次数++;
      } else {
        最近尝试指纹 = 规范指纹;
        同指纹尝试次数 = 1;
        本指纹已触发自愈 = false;
      }
      return 同指纹尝试次数 <= 同指纹最大尝试次数;
    }


    /**
     * 当学校弹窗提示“不能全选一样”时申请一次末题微调自愈机会（每张表严格限 1 次）。
     */
    public boolean 申请全选一样自愈() {
      if (本指纹已触发自愈) {
        return false;
      }
      本指纹已触发自愈 = true;
      return true;
    }


    public boolean 当前可自愈() {
      return !本指纹已触发自愈;
    }


    /**
     * 标记当前表单已成功提交（去重统计，避免弹窗回执与页面跳转二次累加同一门课）。
     */
    public boolean 记录提交成功(String 表单指纹) {
      String 规范指纹 = 规范化指纹(表单指纹);
      if (规范指纹.isEmpty()) {
        规范指纹 = "done_" + (已完成门数 + 1);
      }
      记录实质进展();
      if (已成功提交指纹集.add(规范指纹)) {
        已完成门数++;
        return true;
      }
      return false;
    }


    /**
     * 空列表稳定确认：防止 AJAX 还没填出表格行时被首轮空表头瞬间误判通关。
     * 返回 true 仅当文档全部就绪且连续达到稳定确认门槛。
     */
    public boolean 记录空列表确认并判断是否稳定通关(boolean 文档全部就绪, boolean 有明确空态文案) {
      if (!文档全部就绪) {
        空列表连续确认次数 = 0;
        return false;
      }
      空列表连续确认次数++;
      int 门槛 = 有明确空态文案 ? 空列表明确文案确认次数 : 空列表普通确认次数;
      return 空列表连续确认次数 >= 门槛;
    }


    public void 重置空列表确认计数() {
      空列表连续确认次数 = 0;
    }


    public int 获取空列表连续确认次数() {
      return 空列表连续确认次数;
    }


    public int 递增同旧表留驻次数() {
      同旧表留驻次数++;
      return 同旧表留驻次数;
    }


    public void 重置同旧表留驻次数() {
      同旧表留驻次数 = 0;
    }


    public boolean 达到总门数上限() {
      return 已完成门数 >= 最大完成上限;
    }


    public int 获取已完成门数() {
      return 已完成门数;
    }


    public String 获取最近尝试指纹() {
      return 最近尝试指纹;
    }


    public int 获取同指纹尝试次数() {
      return 同指纹尝试次数;
    }


    /**
     * 每次轮询未检测到实质进展时递增，返回 true 表示已触发停机保护。
     */
    public boolean 记录无进展并检查熔断() {
      连续无进展次数++;
      return 连续无进展次数 >= 连续无进展最大次数;
    }


    public int 获取连续无进展次数() {
      return 连续无进展次数;
    }


    private static String 规范化指纹(String 原始) {
      return 原始 == null ? "" : 原始.trim();
    }
  }


  private 全自动规则引擎() {
  }


  public static String 规范化场景(String 原始场景) {
    return 场景_辅导员打分.equals(原始场景) ? 场景_辅导员打分 : 场景_老师评教;
  }


  public static String 获取场景默认网址(String 场景) {
    return 场景_辅导员打分.equals(场景) ? 默认辅导员入口网址 : 默认评教入口网址;
  }


  public static String 规范化网址(String 原始网址, String 兜底默认网址) {
    String 有效默认 = (兜底默认网址 == null || 兜底默认网址.trim().isEmpty())
        ? 默认评教入口网址
        : 兜底默认网址.trim();
    if (原始网址 == null) {
      return 有效默认;
    }
    String 清理后 = 原始网址.trim();
    if (清理后.isEmpty()) {
      return 有效默认;
    }
    String 小写 = 清理后.toLowerCase(Locale.ROOT);
    if (!小写.startsWith("http://") && !小写.startsWith("https://")) {
      return "http://" + 清理后;
    }
    return 清理后;
  }


  /**
   * 提取“协议://主机:显式或默认端口”作为同入口比对键，忽略具体子路径与参数。
   */
  public static String 提取主机端口键(String 网址) {
    if (网址 == null || 网址.trim().isEmpty()) {
      return "";
    }
    try {
      String 规范 = 规范化网址(网址, "");
      URI 解析结果 = URI.create(规范);
      String 协议 = 解析结果.getScheme();
      String 主机 = 解析结果.getHost();
      if (协议 == null || 主机 == null || 主机.isEmpty()) {
        return "";
      }
      String 规范协议 = 协议.toLowerCase(Locale.ROOT);
      String 规范主机 = 主机.toLowerCase(Locale.ROOT);
      int 端口 = 解析结果.getPort();
      if (端口 <= 0) {
        端口 = "https".equals(规范协议) ? 443 : 80;
      }
      return 规范协议 + "://" + 规范主机 + ":" + 端口;
    } catch (Exception 忽略) {
      return "";
    }
  }


  public static boolean 网址主机端口匹配(String 当前网址, String 目标入口网址) {
    String 当前键 = 提取主机端口键(当前网址);
    String 目标键 = 提取主机端口键(目标入口网址);
    return !当前键.isEmpty() && 当前键.equals(目标键);
  }


  /**
   * 提取界面展示用的简短端口标识（如 6062 / 6063），外校自定义无端口地址则返回主机简名。
   */
  public static String 提取端口短标识(String 网址, String 场景) {
    try {
      String 规范 = 规范化网址(网址, 获取场景默认网址(场景));
      URI 解析结果 = URI.create(规范);
      int 端口 = 解析结果.getPort();
      if (端口 > 0) {
        return String.valueOf(端口);
      }
      String 主机 = 解析结果.getHost();
      if (主机 != null && !主机.isEmpty()) {
        return 主机.length() > 14 ? 主机.substring(0, 14) : 主机;
      }
    } catch (Exception 忽略) {
    }
    return 场景_辅导员打分.equals(场景) ? "6063" : "6062";
  }


  /**
   * 从 v1.0 / v2.0 旧单键 platform_url 平滑迁移到 v2.1 双模式独立入口：
   * 若旧单键是本校默认 6062 或 6063，则按场景严格锁定回各自专属端口（绝不让旧 6063 污染老师评教 6062）；
   * 若旧单键是外校同学自行填写的其他自定义域名，则合理保留避免升级丢配置。
   */
  public static String 计算平滑迁移入口(String 旧单键网址, String 目标场景) {
    String 规范场景 = 规范化场景(目标场景);
    String 场景默认 = 获取场景默认网址(规范场景);
    if (旧单键网址 == null || 旧单键网址.trim().isEmpty()) {
      return 场景默认;
    }
    String 规范旧址 = 规范化网址(旧单键网址, 场景默认);
    String 旧主机端口 = 提取主机端口键(规范旧址);
    String 校评教键 = "http://" + 默认校园主机 + ":6062";
    String 校辅导员键 = "http://" + 默认校园主机 + ":6063";

    if (旧主机端口.isEmpty() || 校评教键.equals(旧主机端口) || 校辅导员键.equals(旧主机端口)) {
      return 场景默认;
    }
    return 规范旧址;
  }


  /**
   * 判定全自动模式运行中遇到网页 alert / confirm 弹窗时的接管策略。
   * 铁律：对 confirm 弹窗，命中错误/全选一样警告时强制 cancel 绝不强行提交；
   * 仅明确为正向提交/保存确认时才 confirm，且精准放行“请核对是否有误，确认提交吗？”类常见提醒。
   */
  public static 弹窗判定结果 判定全自动弹窗策略(
      boolean 是确认框,
      String 消息文本,
      boolean 允许全选一样自愈
  ) {
    String 紧凑文案 = 消息文本 == null ? "" : 消息文本.replaceAll("\\s+", "");

    // 1. 高危非评教确认词优先交由人工，防止误触发清空/删除等操作
    if (是确认框 && 包含任一关键词(紧凑文案, 高危确认关键词)) {
      return new 弹窗判定结果(弹窗动作.交由人工弹窗, true, "检测到高危操作确认，已交由你亲自决定");
    }

    // 2. “不能全选一样”类防刷提示：confirm 必 cancel 绝不强交，再触发限 1 次末题微调自愈
    if (包含任一关键词(紧凑文案, 全选一样关键词)) {
      if (允许全选一样自愈) {
        return new 弹窗判定结果(弹窗动作.自动确认并微调重试, 是确认框, "检测到不能全选同一档，正在自动微调最后1题重试");
      }
      return new 弹窗判定结果(弹窗动作.自动关闭并停止报错, 是确认框, "已自动微调仍被学校拦截，请查看具体提示");
    }

    // 3. 精准错误/登录失败/验证码/必填未完校验：confirm 必 cancel 绝不强交，立即停机呈报原文
    if (包含任一关键词(紧凑文案, 精准错误拦截关键词)) {
      return new 弹窗判定结果(弹窗动作.自动关闭并停止报错, 是确认框, "学校网页提示异常，已立即停机避免强交或空转");
    }

    // 4. 提交/保存成功回执：自动点掉并推动状态机推进完成
    if (包含任一关键词(紧凑文案, 成功提示关键词)) {
      return new 弹窗判定结果(弹窗动作.自动确认并推进完成, false, "已收到学校网页提交成功提示");
    }

    // 5. 正向提交/保存二次确认（兼容“请核对是否有误，确认提交吗？”）：自动点确定
    if (包含任一关键词(紧凑文案, 正向确认关键词)) {
      return new 弹窗判定结果(弹窗动作.自动确认并继续, false, "已自动确认学校网页的提交提示");
    }

    // 6. 其余未知弹窗：未知 confirm 宁可交人工确保安全；未知普通 alert 温和自动关闭继续
    if (是确认框) {
      return new 弹窗判定结果(弹窗动作.交由人工弹窗, true, "遇到未识别的确认弹窗，已暂停并交给你决定");
    }
    return new 弹窗判定结果(弹窗动作.自动确认并继续, false, "已自动关闭普通通知提示并继续");
  }


  public static String 格式化耗时文案(long 耗时毫秒) {
    long 安全毫秒 = Math.max(0L, 耗时毫秒);
    if (安全毫秒 < 60_000L) {
      double 秒数 = 安全毫秒 / 1000.0;
      return String.format(Locale.ROOT, "%.1f秒", 秒数);
    }
    long 总秒 = 安全毫秒 / 1000L;
    long 分钟 = 总秒 / 60L;
    long 余秒 = 总秒 % 60L;
    return 分钟 + "分" + 余秒 + "秒";
  }


  private static boolean 包含任一关键词(String 文本, String[] 关键词表) {
    if (文本 == null || 文本.isEmpty()) {
      return false;
    }
    for (String 词 : 关键词表) {
      if (文本.contains(词)) {
        return true;
      }
    }
    return false;
  }
}
