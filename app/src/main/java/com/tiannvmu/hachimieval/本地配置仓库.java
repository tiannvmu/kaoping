package com.tiannvmu.hachimieval;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * 封装本机 SharedPreferences 配置读写，集中管理双场景状态、平台地址、账密偏好与快捷开关。
 * 与界面解耦，避免存储键名散落导致读写不一致，同时向下兼容 v1.0 已存配置。
 */
public final class 本地配置仓库 {

  // 默认青果平台入口，方便同学们安装后直接登录，也允许自由修改为其他兼容地址
  public static final String 默认平台网址 = "http://123.184.7.2:6063/";

  // 场景标识常量（供本机持久化与脚本内核共用）
  public static final String 场景_老师评教 = "teacher";

  public static final String 场景_辅导员打分 = "counselor";

  // 两个场景各自默认好评语，仅在页面存在空评语框时自动补全
  public static final String 默认老师好评语 = "老师备课认真、讲解清晰，收获很大！";

  public static final String 默认辅导员好评语 = "老师工作认真负责，关心同学，非常感谢！";

  private static final String 存储文件名 = "hachimi_eval_prefs";

  private static final String 键_当前场景 = "current_scene";

  private static final String 键_平台网址 = "platform_url";

  private static final String 键_记住账密 = "remember_credentials";

  private static final String 键_学号 = "student_account";

  private static final String 键_密码 = "student_secret";

  private static final String 键_自动提交 = "auto_submit_save";

  private static final String 键_防全选一样 = "anti_all_same";

  private static final String 键_自动连评 = "auto_continue_courses";

  // 保留 v1.0 键名作为辅导员好评语，确保旧版本升级后配置无缝延续
  private static final String 键_辅导员评语 = "default_comment";

  private static final String 键_老师评语 = "teacher_comment";

  private final SharedPreferences 本地存储;


  public 本地配置仓库(Context 上下文) {
    // 仅本应用私有模式可读，防止其他普通应用访问本地偏好
    this.本地存储 = 上下文.getApplicationContext()
        .getSharedPreferences(存储文件名, Context.MODE_PRIVATE);
  }


  public String 读取当前场景() {
    String 场景 = 本地存储.getString(键_当前场景, 场景_老师评教);
    return 场景_辅导员打分.equals(场景) ? 场景_辅导员打分 : 场景_老师评教;
  }


  public void 保存当前场景(String 场景) {
    String 规范场景 = 场景_辅导员打分.equals(场景) ? 场景_辅导员打分 : 场景_老师评教;
    本地存储.edit().putString(键_当前场景, 规范场景).apply();
  }


  public String 读取平台网址() {
    String 网址 = 本地存储.getString(键_平台网址, 默认平台网址);
    return 规范化网址(网址);
  }


  public boolean 读取是否记住账密() {
    return 本地存储.getBoolean(键_记住账密, true);
  }


  public String 读取学号() {
    if (!读取是否记住账密()) {
      return "";
    }
    return 本地存储.getString(键_学号, "");
  }


  public String 读取密码() {
    if (!读取是否记住账密()) {
      return "";
    }
    return 本地存储.getString(键_密码, "");
  }


  public boolean 读取是否自动提交() {
    // 默认关闭自动提交，让同学在交卷前先扫一眼确认更安心
    return 本地存储.getBoolean(键_自动提交, false);
  }


  public boolean 读取是否防全选一样() {
    // 默认关闭，仅在平台拦截“所有选项不能完全一致”时按需开启
    return 本地存储.getBoolean(键_防全选一样, false);
  }


  public boolean 读取是否自动连评() {
    // 默认关闭，开启后仅在老师评教模式下自动连续打开下一门待评课
    return 本地存储.getBoolean(键_自动连评, false);
  }


  public String 读取场景评语(String 场景) {
    boolean 是辅导员 = 场景_辅导员打分.equals(场景);
    String 键名 = 是辅导员 ? 键_辅导员评语 : 键_老师评语;
    String 默认值 = 是辅导员 ? 默认辅导员好评语 : 默认老师好评语;
    String 评语 = 本地存储.getString(键名, 默认值);
    if (评语 == null || 评语.trim().isEmpty()) {
      return 默认值;
    }
    return 评语;
  }


  public void 清除本机账密() {
    本地存储.edit()
        .putBoolean(键_记住账密, false)
        .remove(键_学号)
        .remove(键_密码)
        .apply();
  }


  public void 保存全部配置(
      String 当前场景,
      String 平台网址,
      boolean 记住账密,
      String 学号,
      String 密码,
      boolean 自动提交,
      boolean 防全选一样,
      boolean 自动连评,
      String 当前场景评语
  ) {
    boolean 是辅导员 = 场景_辅导员打分.equals(当前场景);
    String 规范场景 = 是辅导员 ? 场景_辅导员打分 : 场景_老师评教;
    String 评语键 = 是辅导员 ? 键_辅导员评语 : 键_老师评语;
    String 默认评语 = 是辅导员 ? 默认辅导员好评语 : 默认老师好评语;

    SharedPreferences.Editor 编辑器 = 本地存储.edit();
    编辑器.putString(键_当前场景, 规范场景);
    编辑器.putString(键_平台网址, 规范化网址(平台网址));
    编辑器.putBoolean(键_记住账密, 记住账密);
    编辑器.putBoolean(键_自动提交, 自动提交);
    编辑器.putBoolean(键_防全选一样, 防全选一样);
    编辑器.putBoolean(键_自动连评, 自动连评);

    String 有效评语 = (当前场景评语 == null || 当前场景评语.trim().isEmpty())
        ? 默认评语
        : 当前场景评语.trim();
    编辑器.putString(评语键, 有效评语);

    // 取消记住账密时立即抹除历史存储，避免本机残留敏感凭据
    if (记住账密) {
      编辑器.putString(键_学号, 学号 == null ? "" : 学号.trim());
      编辑器.putString(键_密码, 密码 == null ? "" : 密码);
    } else {
      编辑器.remove(键_学号);
      编辑器.remove(键_密码);
    }
    编辑器.apply();
  }


  public static String 规范化网址(String 原始网址) {
    if (原始网址 == null) {
      return 默认平台网址;
    }
    String 清理后 = 原始网址.trim();
    if (清理后.isEmpty()) {
      return 默认平台网址;
    }
    String 小写 = 清理后.toLowerCase();
    if (!小写.startsWith("http://") && !小写.startsWith("https://")) {
      return "http://" + 清理后;
    }
    return 清理后;
  }
}
