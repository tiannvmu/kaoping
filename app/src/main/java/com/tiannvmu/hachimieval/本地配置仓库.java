package com.tiannvmu.hachimieval;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * 封装本机 SharedPreferences 配置读写，集中管理双场景独立入口端口、账密偏好与全自动开关。
 * 与界面解耦并内置 v1.0 / v2.0 → v2.1 平滑升级迁移，彻底避免 6062 与 6063 端口串线。
 */
public final class 本地配置仓库 {

  // 场景标识常量（供本机持久化与脚本内核共用）
  public static final String 场景_老师评教 = 全自动规则引擎.场景_老师评教;

  public static final String 场景_辅导员打分 = 全自动规则引擎.场景_辅导员打分;

  // 双模式独立默认入口网址
  public static final String 默认评教入口网址 = 全自动规则引擎.默认评教入口网址;

  public static final String 默认辅导员入口网址 = 全自动规则引擎.默认辅导员入口网址;

  // 兼容旧版公开常量，指向辅导员默认入口
  public static final String 默认平台网址 = 默认辅导员入口网址;

  // 两个场景各自默认好评语，仅在页面存在空评语框时自动补全
  public static final String 默认老师好评语 = "老师备课认真、讲解清晰，收获很大！";

  public static final String 默认辅导员好评语 = "老师工作认真负责，关心同学，非常感谢！";

  private static final String 存储文件名 = "hachimi_eval_prefs";

  private static final int 当前配置架构版本 = 21;

  private static final String 键_配置版本 = "config_schema_version";

  private static final String 键_当前场景 = "current_scene";

  // v1.0 / v2.0 旧单键，仅用于平滑迁徙只读，绝不再作为双模式共享写入键
  private static final String 键_旧平台网址 = "platform_url";

  // v2.1 起按业务场景彻底隔离入口网址，杜绝 6062 与 6063 互相覆盖
  private static final String 键_评教入口网址 = "teacher_entry_url";

  private static final String 键_辅导员入口网址 = "counselor_entry_url";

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
    执行平滑升级迁移();
  }


  /**
   * 幂等执行旧版单键配置到 v2.1 双端口独立配置的无痛迁移：
   * 若旧单键保存的是 :6063，绝不覆写老师评教的 :6062 默认值；同时为 v2.1 启用一键全自动默认开关。
   */
  private void 执行平滑升级迁移() {
    int 已存版本 = 本地存储.getInt(键_配置版本, 0);
    if (已存版本 >= 当前配置架构版本) {
      return;
    }

    String 旧单键网址 = 本地存储.getString(键_旧平台网址, null);
    SharedPreferences.Editor 编辑器 = 本地存储.edit();

    if (!本地存储.contains(键_评教入口网址)) {
      String 迁移评教网址 = 全自动规则引擎.计算平滑迁移入口(旧单键网址, 场景_老师评教);
      编辑器.putString(键_评教入口网址, 迁移评教网址);
    }

    if (!本地存储.contains(键_辅导员入口网址)) {
      String 迁移辅导员网址 = 全自动规则引擎.计算平滑迁移入口(旧单键网址, 场景_辅导员打分);
      编辑器.putString(键_辅导员入口网址, 迁移辅导员网址);
    }

    // v2.1 主打「点一下全自动从头到尾通关」，升级/首装默认开启自动提交与自动连评
    编辑器.putBoolean(键_自动提交, true);
    编辑器.putBoolean(键_自动连评, true);
    编辑器.putInt(键_配置版本, 当前配置架构版本);
    编辑器.apply();
  }


  public String 读取当前场景() {
    String 场景 = 本地存储.getString(键_当前场景, 场景_老师评教);
    return 全自动规则引擎.规范化场景(场景);
  }


  public void 保存当前场景(String 场景) {
    本地存储.edit().putString(键_当前场景, 全自动规则引擎.规范化场景(场景)).apply();
  }


  public String 读取场景入口网址(String 场景) {
    boolean 是辅导员 = 场景_辅导员打分.equals(场景);
    String 键名 = 是辅导员 ? 键_辅导员入口网址 : 键_评教入口网址;
    String 默认值 = 是辅导员 ? 默认辅导员入口网址 : 默认评教入口网址;
    String 网址 = 本地存储.getString(键名, 默认值);
    return 全自动规则引擎.规范化网址(网址, 默认值);
  }


  public void 保存场景入口网址(String 场景, String 原始网址) {
    boolean 是辅导员 = 场景_辅导员打分.equals(场景);
    String 键名 = 是辅导员 ? 键_辅导员入口网址 : 键_评教入口网址;
    String 默认值 = 是辅导员 ? 默认辅导员入口网址 : 默认评教入口网址;
    本地存储.edit().putString(键名, 全自动规则引擎.规范化网址(原始网址, 默认值)).apply();
  }


  public String 恢复场景默认网址(String 场景) {
    String 默认值 = 全自动规则引擎.获取场景默认网址(场景);
    保存场景入口网址(场景, 默认值);
    return 默认值;
  }


  public String 读取平台网址() {
    return 读取场景入口网址(读取当前场景());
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
    return 本地存储.getBoolean(键_自动提交, true);
  }


  public boolean 读取是否防全选一样() {
    // 默认关闭，若全自动中学校提示不能全选一样还会自动触发 1 次末题微调自愈
    return 本地存储.getBoolean(键_防全选一样, false);
  }


  public boolean 读取是否自动连评() {
    return 本地存储.getBoolean(键_自动连评, true);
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
      String 当前场景入口网址,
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
    String 网址键 = 是辅导员 ? 键_辅导员入口网址 : 键_评教入口网址;
    String 默认网址 = 是辅导员 ? 默认辅导员入口网址 : 默认评教入口网址;
    String 评语键 = 是辅导员 ? 键_辅导员评语 : 键_老师评语;
    String 默认评语 = 是辅导员 ? 默认辅导员好评语 : 默认老师好评语;

    SharedPreferences.Editor 编辑器 = 本地存储.edit();
    编辑器.putString(键_当前场景, 规范场景);
    编辑器.putString(网址键, 全自动规则引擎.规范化网址(当前场景入口网址, 默认网址));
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
    return 全自动规则引擎.规范化网址(原始网址, 默认评教入口网址);
  }


  public static String 规范化场景网址(String 原始网址, String 场景) {
    return 全自动规则引擎.规范化网址(原始网址, 全自动规则引擎.获取场景默认网址(场景));
  }
}
