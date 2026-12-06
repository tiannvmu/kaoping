package com.tiannvmu.hachimieval;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * 封装本机 SharedPreferences 配置读写，集中管理平台地址、账密偏好与默认评语。
 * 与界面解耦，避免存储键名散落导致读写不一致。
 */
public final class 本地配置仓库 {

  // 默认考评平台入口，方便开箱即用并支持用户自由改为其他兼容平台
  public static final String 默认平台网址 = "http://123.184.7.2:6063/";

  // 默认正向评价语，仅在页面存在空评语框时填入
  public static final String 默认好评语 = "老师工作认真负责，关心同学，非常感谢！";

  private static final String 存储文件名 = "hachimi_eval_prefs";

  private static final String 键_平台网址 = "platform_url";

  private static final String 键_记住账密 = "remember_credentials";

  private static final String 键_学号 = "student_account";

  private static final String 键_密码 = "student_secret";

  private static final String 键_自动保存 = "auto_submit_save";

  private static final String 键_默认评语 = "default_comment";

  private final SharedPreferences 本地存储;


  public 本地配置仓库(Context 上下文) {
    // 仅本应用私有模式可读，防止其他普通应用访问本地偏好
    this.本地存储 = 上下文.getApplicationContext()
        .getSharedPreferences(存储文件名, Context.MODE_PRIVATE);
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


  public boolean 读取是否自动保存() {
    // 默认关闭自动保存，让用户在最终提交前有机会扫一眼确认结果
    return 本地存储.getBoolean(键_自动保存, false);
  }


  public String 读取默认评语() {
    String 评语 = 本地存储.getString(键_默认评语, 默认好评语);
    if (评语 == null || 评语.trim().isEmpty()) {
      return 默认好评语;
    }
    return 评语;
  }


  public void 保存全部配置(
      String 平台网址,
      boolean 记住账密,
      String 学号,
      String 密码,
      boolean 自动保存,
      String 评语
  ) {
    SharedPreferences.Editor 编辑器 = 本地存储.edit();
    编辑器.putString(键_平台网址, 规范化网址(平台网址));
    编辑器.putBoolean(键_记住账密, 记住账密);
    编辑器.putBoolean(键_自动保存, 自动保存);

    String 有效评语 = (评语 == null || 评语.trim().isEmpty()) ? 默认好评语 : 评语.trim();
    编辑器.putString(键_默认评语, 有效评语);

    // 取消记住账密时立即抹除历史存储，避免本地残留敏感凭据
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
