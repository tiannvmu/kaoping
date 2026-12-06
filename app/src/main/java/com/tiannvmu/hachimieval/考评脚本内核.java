package com.tiannvmu.hachimieval;

/**
 * 纯静态脚本生成引擎，负责生成与 WebView 页面交互的自动化 JavaScript。
 * 刻意不依赖任何 Android 类，便于在 JVM 与 Node.js 沙箱中直接开展行为级单元测试。
 */
public final class 考评脚本内核 {

  // 独立于 Android 配置仓库的默认好评语常量，确保本类彻底零 Android 依赖
  public static final String 默认好评语 = "老师工作认真负责，关心同学，非常感谢！";

  private 考评脚本内核() {
  }


  /**
   * 安全转义为单引号 JavaScript 字符串，防止引号、换行或脚本闭合标签破坏语法。
   */
  public static String 转义为Js字符串(String 原始文本) {
    if (原始文本 == null) {
      return "''";
    }
    StringBuilder 结果 = new StringBuilder(原始文本.length() + 8);
    结果.append('\'');
    for (int 索引 = 0; 索引 < 原始文本.length(); 索引++) {
      char 字符 = 原始文本.charAt(索引);
      switch (字符) {
        case '\\':
          结果.append("\\\\");
          break;
        case '\'':
          结果.append("\\'");
          break;
        case '"':
          结果.append("\\\"");
          break;
        case '\n':
          结果.append("\\n");
          break;
        case '\r':
          结果.append("\\r");
          break;
        case '\t':
          结果.append("\\t");
          break;
        case '\u2028':
          结果.append("\\u2028");
          break;
        case '\u2029':
          结果.append("\\u2029");
          break;
        case '<':
          // 规避内嵌 script 标签提前闭合的边界风险
          结果.append("\\x3c");
          break;
        default:
          结果.append(字符);
          break;
      }
    }
    结果.append('\'');
    return 结果.toString();
  }


  /**
   * 构造注入到各脚本 IIFE 内部的公共工具函数，不向网页全局 window 暴露任何变量。
   */
  private static String 构建通用辅助脚本() {
    return """
      var 评价词库 = [
        '非常优秀', '优秀', '非常满意', '非常称职', '完全同意',
        '最优', '很满意', '满意', '称职', '很好', '优'
      ];


      function 收集同源文档(根窗口, 最大深度) {
        var 结果 = [];
        var 已访问 = [];

        function 遍历(当前窗口, 路径, 深度) {
          var 当前文档 = null;
          try {
            当前文档 = 当前窗口 && 当前窗口.document;
          } catch (错误) {
            return;
          }
          if (!当前文档 || 已访问.indexOf(当前文档) !== -1) {
            return;
          }
          已访问.push(当前文档);
          结果.push({ 窗口: 当前窗口, 文档: 当前文档, 路径: 路径 });
          if (深度 >= 最大深度) {
            return;
          }

          var 帧节点表 = [];
          try {
            帧节点表 = 当前文档.querySelectorAll('iframe, frame');
          } catch (错误) {
            帧节点表 = [];
          }
          for (var 序号 = 0; 序号 < 帧节点表.length; 序号++) {
            var 帧节点 = 帧节点表[序号];
            var 标签 = (帧节点.tagName || 'frame').toLowerCase();
            try {
              if (帧节点.contentWindow) {
                遍历(帧节点.contentWindow, 路径 + '/' + 标签 + '[' + 序号 + ']', 深度 + 1);
              }
            } catch (错误) {
              // 跨域帧按浏览器同源策略静默跳过
            }
          }

          try {
            var 子帧数 = 当前窗口.frames ? 当前窗口.frames.length : 0;
            for (var 帧索引 = 0; 帧索引 < 子帧数; 帧索引++) {
              遍历(当前窗口.frames[帧索引], 路径 + '/frames[' + 帧索引 + ']', 深度 + 1);
            }
          } catch (错误) {
            // 忽略受限子帧集合访问异常
          }
        }

        遍历(根窗口, 'top', 0);
        return 结果;
      }


      function 元素可见(节点, 所属窗口) {
        if (!节点) {
          return false;
        }
        if (节点.hidden) {
          return false;
        }
        var 标签 = (节点.tagName || '').toUpperCase();
        if (标签 === 'INPUT' && String(节点.type || '').toLowerCase() === 'hidden') {
          return false;
        }

        var 游标 = 节点;
        var 步数 = 0;
        while (游标 && 步数 < 30) {
          步数++;
          if (游标.hidden) {
            return false;
          }
          var 样式 = null;
          try {
            样式 = (所属窗口 && 所属窗口.getComputedStyle)
              ? 所属窗口.getComputedStyle(游标)
              : 游标.style;
          } catch (错误) {
            样式 = 游标.style;
          }
          if (样式) {
            if (样式.display === 'none' || 样式.visibility === 'hidden' || 样式.opacity === '0') {
              return false;
            }
          }
          游标 = 游标.parentElement;
        }

        if ('offsetParent' in 节点 && 节点.offsetParent === null) {
          var 自身样式 = null;
          try {
            自身样式 = (所属窗口 && 所属窗口.getComputedStyle)
              ? 所属窗口.getComputedStyle(节点)
              : 节点.style;
          } catch (错误) {
            自身样式 = 节点.style;
          }
          var 定位 = 自身样式 ? 自身样式.position : '';
          if (定位 !== 'fixed' && 标签 !== 'BODY' && 标签 !== 'HTML') {
            return false;
          }
        }
        return true;
      }


      function 派发变更事件(节点, 所属窗口) {
        if (!节点 || typeof 节点.dispatchEvent !== 'function') {
          return;
        }
        var 事件列表 = [
          { 名称: 'focus', 冒泡: false },
          { 名称: 'input', 冒泡: true },
          { 名称: 'change', 冒泡: true },
          { 名称: 'blur', 冒泡: false }
        ];
        var 事件构造器 = (所属窗口 && 所属窗口.Event) ? 所属窗口.Event : Event;
        for (var 序号 = 0; 序号 < 事件列表.length; 序号++) {
          var 项 = 事件列表[序号];
          try {
            节点.dispatchEvent(new 事件构造器(项.名称, { bubbles: 项.冒泡 }));
          } catch (错误) {
            // 兜底兼容不支持标准 Event 构造器的极老内核
            try {
              var 旧事件 = 节点.ownerDocument.createEvent('Event');
              旧事件.initEvent(项.名称, 项.冒泡, true);
              节点.dispatchEvent(旧事件);
            } catch (忽略) {
            }
          }
        }
      }


      function 规范空白(文本) {
        return String(文本 || '').replace(/\\s+/g, ' ').trim();
      }


      function 提取节点文案(节点) {
        if (!节点) {
          return '';
        }
        var 标签 = (节点.tagName || '').toUpperCase();
        if (标签 === 'INPUT') {
          return 规范空白(节点.value || '');
        }
        return 规范空白(节点.textContent || '');
      }


      function 计算评价优先级(原始文本) {
        var 文本 = String(原始文本 || '').replace(/\\s+/g, '');
        if (!文本 || 文本.indexOf('请选择') !== -1 || /^[-—_=]+$/.test(文本)) {
          return -1;
        }
        // 拦截否定或低分评价项，避免“不满意/不合格”被正向词包含误命中
        if (/[不差劣低弱未无]/.test(文本)) {
          return -1;
        }
        // 放行“非常”，拦截“非优秀/非称职”等否定前缀
        if (文本.replace(/非常/g, '').indexOf('非') !== -1) {
          return -1;
        }

        for (var 精准序号 = 0; 精准序号 < 评价词库.length; 精准序号++) {
          if (文本 === 评价词库[精准序号]) {
            return 1000 - 精准序号;
          }
        }

        for (var 包含序号 = 0; 包含序号 < 评价词库.length; 包含序号++) {
          var 词 = 评价词库[包含序号];
          if (词 === '优') {
            // 单字“优”要求严格边界，防止误触“优先/优化”等非评价下拉项
            if (/^(?:[A-Za-z0-9]+[\\.、])?优(?:[(（][^()（）]*[)）])?$/.test(文本)) {
              return 500 - 包含序号;
            }
            continue;
          }
          if (文本.indexOf(词) !== -1) {
            return 500 - 包含序号;
          }
        }
        return -1;
      }


      function 查找祖先标签(节点, 目标大写标签) {
        var 游标 = 节点 ? 节点.parentElement : null;
        while (游标) {
          if ((游标.tagName || '').toUpperCase() === 目标大写标签) {
            return 游标;
          }
          游标 = 游标.parentElement;
        }
        return null;
      }


      function 提取单选标签文本(单选节点, 所属文档) {
        if (!单选节点) {
          return '';
        }
        if (单选节点.id && 所属文档) {
          var 标签集合 = 所属文档.querySelectorAll('label');
          for (var 序号 = 0; 序号 < 标签集合.length; 序号++) {
            var 标签节点 = 标签集合[序号];
            var 指向 = 标签节点.getAttribute ? 标签节点.getAttribute('for') : 标签节点.htmlFor;
            if (指向 === 单选节点.id) {
              var 绑定文 = 规范空白(标签节点.textContent || '');
              if (绑定文) {
                return 绑定文;
              }
            }
          }
        }

        var 外层标签 = 查找祖先标签(单选节点, 'LABEL');
        if (外层标签) {
          var 内含单选 = 外层标签.querySelectorAll('input[type="radio"]');
          if (内含单选.length <= 1) {
            var 包裹文 = 规范空白(外层标签.textContent || '');
            if (包裹文) {
              return 包裹文;
            }
          }
        }

        // 沿同级向后采集紧邻文字，遇到下一个输入控件或换行即止，防止混入同格其他选项
        var 片段 = [];
        var 兄弟 = 单选节点.nextSibling;
        var 步数 = 0;
        while (兄弟 && 步数 < 6) {
          步数++;
          if (兄弟.nodeType === 3) {
            var 文本值 = 规范空白(兄弟.nodeValue || '');
            if (文本值) {
              片段.push(文本值);
            }
          } else if (兄弟.nodeType === 1) {
            var 兄弟标签 = (兄弟.tagName || '').toUpperCase();
            if (兄弟标签 === 'INPUT' || 兄弟标签 === 'BR' || 兄弟标签 === 'TD' || 兄弟标签 === 'TR') {
              break;
            }
            var 元素文 = 规范空白(兄弟.textContent || '');
            if (元素文) {
              片段.push(元素文);
            }
          }
          兄弟 = 兄弟.nextSibling;
        }
        if (片段.length > 0) {
          return 规范空白(片段.join(' '));
        }

        var 父节点 = 单选节点.parentElement;
        if (父节点 && 父节点.querySelectorAll('input[type="radio"]').length === 1) {
          var 父文本 = 规范空白(父节点.textContent || '');
          if (父文本) {
            return 父文本;
          }
        }

        var 兜底属性 = 单选节点.title
          || (单选节点.getAttribute && 单选节点.getAttribute('data-label'))
          || (单选节点.getAttribute && 单选节点.getAttribute('aria-label'))
          || 单选节点.value
          || '';
        return 规范空白(兜底属性);
      }


      function 定位保存按钮(文档列表) {
        var 排除词 = [
          '清空', '重置', '检索', '查询', '搜索',
          '取消', '返回', '关闭', '删除', '退出', '登录'
        ];
        var 精准保存词 = [
          '保存', '提交', '保存考评', '提交考评',
          '确认保存', '确认提交', '保存评价', '提交评价'
        ];
        var 最佳候选 = null;
        var 最佳分 = -1;

        for (var 帧号 = 0; 帧号 < 文档列表.length; 帧号++) {
          var 项 = 文档列表[帧号];
          var 候选表 = 项.文档.querySelectorAll(
            'button, input[type="button"], input[type="submit"], a, span[onclick], div[onclick]'
          );
          for (var 序号 = 0; 序号 < 候选表.length; 序号++) {
            var 按钮 = 候选表[序号];
            if (按钮.disabled || !元素可见(按钮, 项.窗口)) {
              continue;
            }
            var 文案 = 提取节点文案(按钮);
            var 紧凑文案 = 文案.replace(/\\s+/g, '');
            var 命中排除 = false;
            for (var 排号 = 0; 排号 < 排除词.length; 排号++) {
              if (紧凑文案.indexOf(排除词[排号]) !== -1) {
                命中排除 = true;
                break;
              }
            }
            if (命中排除) {
              continue;
            }

            var 得分 = -1;
            if (精准保存词.indexOf(紧凑文案) !== -1) {
              得分 = 100;
            } else {
              var 标识 = String(按钮.id || '') + ' ' + String(按钮.name || '');
              var 是保存标识 = /(?:^|[_\\s-])(btnSave|save|tijiao|submit)(?:$|[_\\s-]|btn)/i.test(标识)
                || String(按钮.name || '') === 'btnSave';
              var 含风险标识 = /(cancel|reset|clear|search|query|login|back|close)/i.test(标识);
              if (是保存标识 && !含风险标识) {
                得分 = 50;
              }
            }

            if (得分 > 最佳分) {
              最佳分 = 得分;
              最佳候选 = { 按钮: 按钮, 文案: 文案 || String(按钮.name || 按钮.id || '保存') };
            }
          }
        }
        return 最佳候选;
      }
      """;
  }


  /**
   * 生成青果平台自动登录脚本：兼容假占位框，并严格执行验证码合规门禁。
   */
  public static String 生成自动登录脚本(String 学号, String 密码) {
    String 转义学号 = 转义为Js字符串(学号 == null ? "" : 学号);
    String 转义密码 = 转义为Js字符串(密码 == null ? "" : 密码);
    return "(function() {\n"
        + 构建通用辅助脚本()
        + """
      var 输入学号 = __ACCOUNT__;
      var 输入密码 = __PASSWORD__;
      var 文档列表 = 收集同源文档(window, 5);
      var 登录帧 = null;

      for (var 帧号 = 0; 帧号 < 文档列表.length; 帧号++) {
        var 候选文档 = 文档列表[帧号].文档;
        if (候选文档.querySelector('#username') || 候选文档.querySelector('#password')) {
          登录帧 = 文档列表[帧号];
          break;
        }
      }

      if (!登录帧) {
        return JSON.stringify({
          阶段: '登录',
          状态: '非登录页',
          消息: '当前页面未发现登录表单，可能已登录'
        });
      }

      var 目标窗 = 登录帧.窗口;
      var 目标文 = 登录帧.文档;
      var 假学号框 = 目标文.querySelector('#username1');
      var 假密码框 = 目标文.querySelector('#password1');
      var 真学号框 = 目标文.querySelector('#username');
      var 真密码框 = 目标文.querySelector('#password');

      // 青果登录页默认展示假占位框，先切回真实输入框再写值
      if (假学号框 && 假学号框.style) {
        假学号框.style.display = 'none';
      }
      if (真学号框) {
        if (真学号框.style && 真学号框.style.display === 'none') {
          真学号框.style.display = 'inline-block';
        }
        真学号框.value = 输入学号;
        派发变更事件(真学号框, 目标窗);
      }

      if (假密码框 && 假密码框.style) {
        假密码框.style.display = 'none';
      }
      if (真密码框) {
        if (真密码框.style && 真密码框.style.display === 'none') {
          真密码框.style.display = 'inline-block';
        }
        真密码框.value = 输入密码;
        派发变更事件(真密码框, 目标窗);
      }

      // 显式合规门禁：一旦发现验证码处于激活或可见态，立即中止自动提交
      var 验图 = 目标文.querySelector('#randpic1');
      var 验框 = 目标文.querySelector('#randnumber');
      var 验证码开关开启 = 目标窗.isxzyzm === true
        || 目标窗.isxzyzm === 'true'
        || 目标窗.isxzyzm === 1;
      var 验图可见 = !!(验图 && 元素可见(验图, 目标窗));
      var 验框可见 = !!(验框 && !验框.disabled && 元素可见(验框, 目标窗));

      if (验证码开关开启 || 验图可见 || 验框可见) {
        return JSON.stringify({
          阶段: '登录',
          状态: '需要验证码',
          消息: '检测到验证码，请在下方网页亲自输入验证码并点登录'
        });
      }

      // 仅在平台默认免验证码态执行提交
      if (typeof 目标窗.checkrand === 'function') {
        目标窗.checkrand();
      } else {
        var 登录按钮 = 目标文.querySelector('#login')
          || 目标文.querySelector('button[type="submit"], input[type="submit"]');
        if (登录按钮 && typeof 登录按钮.click === 'function') {
          登录按钮.click();
        }
      }

      return JSON.stringify({
        阶段: '登录',
        状态: '已提交',
        消息: '已自动填充学号密码并提交登录'
      });
    })();
    """
            .replace("__ACCOUNT__", 转义学号)
            .replace("__PASSWORD__", 转义密码);
  }


  /**
   * 生成导航脚本：自动识别当前处于登录页、主控导航、功能卡片还是已进入考评表单。
   */
  public static String 生成导航到考评页脚本() {
    return "(function() {\n"
        + 构建通用辅助脚本()
        + """
      var 文档列表 = 收集同源文档(window, 5);
      var 区间正则 = /(\\d+(?:\\.\\d+)?)\\s*[-~～至]\\s*(\\d+(?:\\.\\d+)?)/;

      function 判断文档已在考评页(帧项) {
        var 文档 = 帧项.文档;
        var 窗口 = 帧项.窗口;
        var 含分值表头 = false;
        var 含考评标题 = false;

        var 格集合 = 文档.querySelectorAll('th, td, h1, h2, h3, h4, caption, div, span');
        for (var 序号 = 0; 序号 < 格集合.length; 序号++) {
          var 短文 = 规范空白(格集合[序号].textContent || '');
          if (短文.length > 36) {
            continue;
          }
          if (短文.indexOf('分值范围') !== -1) {
            含分值表头 = true;
          }
          if (短文.indexOf('考评辅导员') !== -1) {
            含考评标题 = true;
          }
        }

        var 可填数字框数 = 0;
        var 输入表 = 文档.querySelectorAll('input');
        for (var 输号 = 0; 输号 < 输入表.length; 输号++) {
          var 框 = 输入表[输号];
          var 类型 = String(框.type || 'text').toLowerCase();
          if ((类型 !== 'text' && 类型 !== 'number' && 类型 !== '') || 框.disabled || !元素可见(框, 窗口)) {
            continue;
          }
          var 所在行 = 查找祖先标签(框, 'TR');
          if (所在行) {
            var 行格 = 所在行.querySelectorAll('td, th');
            for (var 列号 = 0; 列号 < 行格.length; 列号++) {
              var 匹配 = 区间正则.exec(规范空白(行格[列号].textContent || ''));
              if (匹配 && parseFloat(匹配[2]) > 0) {
                可填数字框数++;
                break;
              }
            }
          }
        }
        if (可填数字框数 >= 1) {
          return true;
        }

        var 评价下拉数 = 0;
        var 下拉表 = 文档.querySelectorAll('select');
        for (var 下号 = 0; 下号 < 下拉表.length; 下号++) {
          var 下拉 = 下拉表[下号];
          if (下拉.disabled || !元素可见(下拉, 窗口)) {
            continue;
          }
          var 选项表 = 下拉.options || [];
          for (var 选号 = 0; 选号 < 选项表.length; 选号++) {
            if (计算评价优先级(选项表[选号].textContent || 选项表[选号].label || '') > 0) {
              评价下拉数++;
              break;
            }
          }
        }
        if (评价下拉数 >= 2 || (含分值表头 && 评价下拉数 >= 1)) {
          return true;
        }

        var 评价单选组 = {};
        var 评价单选组数 = 0;
        var 单选表 = 文档.querySelectorAll('input[type="radio"]');
        for (var 单号 = 0; 单号 < 单选表.length; 单号++) {
          var 单选 = 单选表[单号];
          if (单选.disabled || !单选.name || !元素可见(单选, 窗口)) {
            continue;
          }
          if (!评价单选组[单选.name] && 计算评价优先级(提取单选标签文本(单选, 文档)) > 0) {
            评价单选组[单选.name] = true;
            评价单选组数++;
          }
        }
        if (评价单选组数 >= 2) {
          return true;
        }

        if (含考评标题 && (可填数字框数 + 评价下拉数 + 评价单选组数 >= 1)) {
          return true;
        }
        return false;
      }


      function 查找最佳可点击节点(匹配判定函数) {
        var 最佳节点 = null;
        var 最佳文本长 = 99999;
        var 最佳子节点数 = 99999;

        for (var 帧号 = 0; 帧号 < 文档列表.length; 帧号++) {
          var 项 = 文档列表[帧号];
          var 候选表 = 项.文档.querySelectorAll(
            'a, button, li, span, div, td, input[type="button"], input[type="submit"], [onclick]'
          );
          for (var 序号 = 0; 序号 < 候选表.length; 序号++) {
            var 节点 = 候选表[序号];
            if (节点.disabled || !元素可见(节点, 项.窗口)) {
              continue;
            }
            var 文案 = 提取节点文案(节点);
            if (!文案 || !匹配判定函数(文案)) {
              continue;
            }
            var 子数 = 节点.children ? 节点.children.length : 0;
            // 优先选最内层紧贴文字的节点，避免点到整块布局容器
            if (子数 < 最佳子节点数 || (子数 === 最佳子节点数 && 文案.length < 最佳文本长)) {
              最佳子节点数 = 子数;
              最佳文本长 = 文案.length;
              最佳节点 = 节点;
            }
          }
        }
        return 最佳节点;
      }


      for (var 判号 = 0; 判号 < 文档列表.length; 判号++) {
        if (判断文档已在考评页(文档列表[判号])) {
          return JSON.stringify({
            状态: '已在考评页',
            消息: '已到达考评页面，准备一键填充'
          });
        }
      }

      var 考评入口 = 查找最佳可点击节点(function(文案) {
        var 紧凑 = 文案.replace(/\\s+/g, '');
        return 紧凑.length <= 24
          && (紧凑.indexOf('辅导员考评') !== -1 || 紧凑.indexOf('考评辅导员') !== -1);
      });
      if (考评入口) {
        考评入口.click();
        return JSON.stringify({
          状态: '已点辅导员考评',
          消息: '正在进入辅导员考评模块...'
        });
      }

      var 主控入口 = 查找最佳可点击节点(function(文案) {
        var 紧凑 = 文案.replace(/\\s+/g, '');
        return 紧凑 === '主控' || 紧凑 === '主控台';
      });
      if (主控入口) {
        主控入口.click();
        return JSON.stringify({
          状态: '已点主控',
          消息: '已点击主控，正在等待功能卡片加载...'
        });
      }

      for (var 登号 = 0; 登号 < 文档列表.length; 登号++) {
        var 登帧 = 文档列表[登号];
        var 账号框 = 登帧.文档.querySelector('#username') || 登帧.文档.querySelector('#username1');
        var 登钮 = 登帧.文档.querySelector('#login');
        if (账号框 && 登钮 && 元素可见(登钮, 登帧.窗口)) {
          return JSON.stringify({
            状态: '在登录页',
            消息: '当前位于登录页'
          });
        }
      }

      return JSON.stringify({
        状态: '等待加载',
        消息: '页面加载中或未识别到主控/考评入口'
      });
    })();
    """;
  }


  /**
   * 生成一键最优填充脚本：满额填充评分框、最优评价下拉与单选、补空评语，并严格躲开筛选干扰控件。
   */
  public static String 生成一键最优填充脚本(boolean 自动保存, String 默认评语) {
    String 有效评语 = (默认评语 == null || 默认评语.trim().isEmpty())
        ? 默认好评语
        : 默认评语.trim();
    return "(function() {\n"
        + 构建通用辅助脚本()
        + """
      var 需要自动保存 = __AUTO_SAVE__;
      var 默认评语 = __DEFAULT_COMMENT__;
      var 文档列表 = 收集同源文档(window, 5);
      var 区间正则 = /(\\d+(?:\\.\\d+)?)\\s*[-~～至]\\s*(\\d+(?:\\.\\d+)?)/;
      var 干扰字段正则 = /(搜索|查询|检索|辅导员|姓名|学号|学年|学期|关键词|关键字|密码|验证码|账号|用户名)/;

      var 统计 = {
        填充数字框: 0,
        填充下拉框: 0,
        填充单选组: 0,
        填充评语: 0,
        已触发保存: false,
        扫描帧数: 文档列表.length,
        详情: []
      };


      function 格式化分值(数值) {
        if (Math.abs(数值 - Math.round(数值)) < 1e-6) {
          return String(Math.round(数值));
        }
        return String(Number(数值.toFixed(2)));
      }


      for (var 帧号 = 0; 帧号 < 文档列表.length; 帧号++) {
        var 项 = 文档列表[帧号];
        var 窗口 = 项.窗口;
        var 文档 = 项.文档;

        // ① 数字分值框：优先精确匹配同行分值区间，避开顶部筛选输入框与 0.00-0.00 文字行
        var 输入表 = 文档.querySelectorAll('input');
        for (var 输号 = 0; 输号 < 输入表.length; 输号++) {
          var 框 = 输入表[输号];
          var 类型 = String(框.type || 'text').toLowerCase();
          if (类型 !== 'text' && 类型 !== 'number' && 类型 !== '') {
            continue;
          }
          if (框.disabled || 框.readOnly || !元素可见(框, 窗口)) {
            continue;
          }

          var 所在行 = 查找祖先标签(框, 'TR');
          var 命中区间 = false;
          var 目标分值 = null;

          if (所在行) {
            var 行单元格 = 所在行.querySelectorAll('td, th');
            for (var 列号 = 0; 列号 < 行单元格.length; 列号++) {
              var 格文 = 规范空白(行单元格[列号].textContent || '');
              var 匹配 = 区间正则.exec(格文);
              if (匹配) {
                命中区间 = true;
                var 最大值 = parseFloat(匹配[2]);
                if (!isNaN(最大值) && 最大值 > 0) {
                  目标分值 = 格式化分值(最大值);
                }
                break;
              }
            }
          }

          // 兜底：无区间列但明确属于评分表且语义命名指向分数，同时严格排除筛选干扰词
          if (!命中区间) {
            var 框标识 = String(框.id || '') + ' ' + String(框.name || '');
            var 框提示 = String(框.placeholder || '');
            var 行文本 = 所在行 ? 规范空白(所在行.textContent || '') : '';
            var 祖先表 = 查找祖先标签(框, 'TABLE');
            var 表文本 = 祖先表 ? 规范空白(祖先表.textContent || '').slice(0, 300) : '';
            var 像评分框 = /(score|fs|pf|df|fz|point|grade)/i.test(框标识);
            var 在评分表内 = /(评分|考评|分值|评价|指标)/.test(表文本);
            var 含干扰词 = 干扰字段正则.test(框标识 + ' ' + 框提示 + ' ' + 行文本);

            if (像评分框 && 在评分表内 && !含干扰词) {
              var 属性上限 = parseFloat(框.getAttribute ? 框.getAttribute('max') : '');
              目标分值 = (!isNaN(属性上限) && 属性上限 > 0) ? 格式化分值(属性上限) : '10';
            }
          }

          if (目标分值 !== null) {
            框.value = 目标分值;
            派发变更事件(框, 窗口);
            统计.填充数字框++;
            统计.详情.push('数字框[' + (框.name || 框.id || 统计.填充数字框) + ']=' + 目标分值);
          }
        }

        // ② 评价下拉框：仅当选项命中正向评价词库才改写，天然跳过学年学期等筛选下拉
        var 下拉表 = 文档.querySelectorAll('select');
        for (var 下号 = 0; 下号 < 下拉表.length; 下号++) {
          var 下拉 = 下拉表[下号];
          if (下拉.disabled || !元素可见(下拉, 窗口)) {
            continue;
          }
          var 选项表 = 下拉.options || [];
          var 最佳索引 = -1;
          var 最佳得分 = -1;
          var 最佳文案 = '';

          for (var 选号 = 0; 选号 < 选项表.length; 选号++) {
            var 选项 = 选项表[选号];
            if (选项.disabled) {
              continue;
            }
            var 选项文 = 规范空白(选项.textContent || 选项.label || '');
            var 得分 = 计算评价优先级(选项文);
            if (得分 > 最佳得分) {
              最佳得分 = 得分;
              最佳索引 = 选号;
              最佳文案 = 选项文;
            }
          }

          if (最佳索引 >= 0 && 最佳得分 > 0) {
            下拉.selectedIndex = 最佳索引;
            if (选项表[最佳索引] && 'value' in 选项表[最佳索引]) {
              下拉.value = 选项表[最佳索引].value;
            }
            派发变更事件(下拉, 窗口);
            统计.填充下拉框++;
            统计.详情.push('下拉框[' + (下拉.name || 下拉.id || 统计.填充下拉框) + ']=' + 最佳文案);
          }
        }

        // ③ 评价单选组：按 name 分组并仅操作命中评价词库的组，绝不动筛选单选组
        var 单选表 = 文档.querySelectorAll('input[type="radio"]');
        var 分组表 = {};
        var 组名顺序 = [];
        for (var 单号 = 0; 单号 < 单选表.length; 单号++) {
          var 单选 = 单选表[单号];
          if (单选.disabled || !单选.name || !元素可见(单选, 窗口)) {
            continue;
          }
          if (!分组表[单选.name]) {
            分组表[单选.name] = [];
            组名顺序.push(单选.name);
          }
          分组表[单选.name].push(单选);
        }

        for (var 组号 = 0; 组号 < 组名顺序.length; 组号++) {
          var 组名 = 组名顺序[组号];
          var 组内项 = 分组表[组名];
          var 最优节点 = null;
          var 最优分 = -1;
          var 最优文 = '';

          for (var 项号 = 0; 项号 < 组内项.length; 项号++) {
            var 候选 = 组内项[项号];
            var 选项标签 = 提取单选标签文本(候选, 文档);
            var 分数 = 计算评价优先级(选项标签);
            if (分数 > 最优分) {
              最优分 = 分数;
              最优节点 = 候选;
              最优文 = 选项标签;
            }
          }

          if (最优节点 && 最优分 > 0) {
            最优节点.checked = true;
            if (typeof 最优节点.click === 'function') {
              最优节点.click();
            }
            派发变更事件(最优节点, 窗口);
            统计.填充单选组++;
            统计.详情.push('单选组[' + 组名 + ']=' + 最优文);
          }
        }

        // ④ 评语框：只补空评语，避免覆盖用户手动写下的意见
        var 评语表 = 文档.querySelectorAll('textarea');
        for (var 评号 = 0; 评号 < 评语表.length; 评号++) {
          var 评语框 = 评语表[评号];
          if (评语框.disabled || 评语框.readOnly || !元素可见(评语框, 窗口)) {
            continue;
          }
          if (String(评语框.value || '').trim() === '') {
            评语框.value = 默认评语;
            派发变更事件(评语框, 窗口);
            统计.填充评语++;
            统计.详情.push('评语框[' + (评语框.name || 评语框.id || 统计.填充评语) + ']已填');
          }
        }
      }

      var 总填充数 = 统计.填充数字框 + 统计.填充下拉框 + 统计.填充单选组 + 统计.填充评语;
      if (需要自动保存 && 总填充数 > 0) {
        var 保存目标 = 定位保存按钮(文档列表);
        if (保存目标 && 保存目标.按钮) {
          保存目标.按钮.click();
          统计.已触发保存 = true;
          统计.详情.push('已触发保存:' + 保存目标.文案);
        }
      }

      return JSON.stringify(统计);
    })();
    """
            .replace("__AUTO_SAVE__", 自动保存 ? "true" : "false")
            .replace("__DEFAULT_COMMENT__", 转义为Js字符串(有效评语));
  }


  /**
   * 单独触发当前考评页的保存按钮，供用户复核后手动一键提交。
   */
  public static String 生成点击保存脚本() {
    return "(function() {\n"
        + 构建通用辅助脚本()
        + """
      var 文档列表 = 收集同源文档(window, 5);
      var 保存目标 = 定位保存按钮(文档列表);
      if (保存目标 && 保存目标.按钮) {
        保存目标.按钮.click();
        return JSON.stringify({
          已触发保存: true,
          按钮文案: 保存目标.文案,
          消息: '已点击保存按钮（' + 保存目标.文案 + '）'
        });
      }
      return JSON.stringify({
        已触发保存: false,
        按钮文案: '',
        消息: '当前页面未找到可见的保存按钮'
      });
    })();
    """;
  }


  /**
   * 生成脱敏页面结构诊断脚本：只输出帧路径、表头、按钮与控件骨架，绝不读取输入框值或隐私正文。
   */
  public static String 生成匿名诊断脚本() {
    return "(function() {\n"
        + 构建通用辅助脚本()
        + """
      var 文档列表 = 收集同源文档(window, 5);
      var 帧摘要 = [];


      function 脱敏短文本(原始文, 最大长) {
        var 清理 = 规范空白(原始文 || '').replace(/\\d{5,}/g, '***');
        if (清理.length > 最大长) {
          return 清理.slice(0, 最大长) + '...';
        }
        return 清理;
      }


      for (var 帧号 = 0; 帧号 < 文档列表.length; 帧号++) {
        var 项 = 文档列表[帧号];
        var 窗口 = 项.窗口;
        var 文档 = 项.文档;

        var 路径名 = '';
        try {
          // 刻意只取 pathname，舍弃 query/hash 以防泄露令牌或学号参数
          路径名 = (窗口.location && 窗口.location.pathname) ? String(窗口.location.pathname) : '';
        } catch (错误) {
          路径名 = '';
        }

        var 表头列表 = [];
        var 表头节点 = 文档.querySelectorAll('th');
        for (var 头号 = 0; 头号 < 表头节点.length && 表头列表.length < 30; 头号++) {
          var 头文 = 脱敏短文本(表头节点[头号].textContent, 20);
          if (头文) {
            表头列表.push(头文);
          }
        }

        var 按钮列表 = [];
        var 按钮节点 = 文档.querySelectorAll('button, input[type="button"], input[type="submit"]');
        for (var 钮号 = 0; 钮号 < 按钮节点.length && 按钮列表.length < 25; 钮号++) {
          var 钮 = 按钮节点[钮号];
          if (!元素可见(钮, 窗口)) {
            continue;
          }
          var 钮文 = 脱敏短文本(提取节点文案(钮), 16);
          if (钮文) {
            按钮列表.push(钮文);
          }
        }

        var 控件骨架 = [];
        var 控件节点 = 文档.querySelectorAll('input, select, textarea');
        for (var 控号 = 0; 控号 < 控件节点.length && 控件骨架.length < 80; 控号++) {
          var 控 = 控件节点[控号];
          var 标签 = (控.tagName || '').toLowerCase();
          // 严格禁止输出 value / defaultValue / placeholder 之外的个人内容
          控件骨架.push({
            标签: 标签,
            类型: 标签 === 'input' ? String(控.type || 'text').toLowerCase() : 标签,
            id: String(控.id || ''),
            name: String(控.name || ''),
            可见: 元素可见(控, 窗口),
            禁用: !!控.disabled,
            选项数: 标签 === 'select' && 控.options ? 控.options.length : 0
          });
        }

        帧摘要.push({
          帧路径: 项.路径,
          路径名: 脱敏短文本(路径名, 80),
          标题: 脱敏短文本(文档.title || '', 30),
          表头列表: 表头列表,
          可见按钮: 按钮列表,
          控件骨架: 控件骨架
        });
      }

      return JSON.stringify({
        诊断版本: '1.0',
        帧总数: 帧摘要.length,
        帧详情: 帧摘要
      }, null, 2);
    })();
    """;
  }
}
