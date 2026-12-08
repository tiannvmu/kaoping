package com.tiannvmu.hachimieval;

import java.util.Collections;
import java.util.Set;

/**
 * 纯静态脚本生成引擎，负责生成与 WebView 页面交互的自动化 JavaScript。
 * 刻意不依赖任何 Android 类，便于在 JVM 与 Node.js 沙箱中直接开展行为级单元测试。
 */
public final class 考评脚本内核 {

  // 场景标识常量，与本地配置仓库和全自动规则引擎保持一致
  public static final String 场景_老师评教 = 全自动规则引擎.场景_老师评教;

  public static final String 场景_辅导员打分 = 全自动规则引擎.场景_辅导员打分;

  // 独立于 Android 配置仓库的默认好评语常量，确保本类彻底零 Android 依赖
  public static final String 默认老师好评语 = "老师备课认真、讲解清晰，收获很大！";

  public static final String 默认辅导员好评语 = "老师工作认真负责，关心同学，非常感谢！";

  // 保留 v1.0 公开常量名，确保既有调用方与测试无缝兼容
  public static final String 默认好评语 = 默认辅导员好评语;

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
   * 将屏蔽菜单键集合序列化为 JS 对象字面量，便于导航脚本在冷却期内跳过重复点击。
   */
  private static String 构建屏蔽键对象字面量(Set<String> 屏蔽键集) {
    if (屏蔽键集 == null || 屏蔽键集.isEmpty()) {
      return "{}";
    }
    StringBuilder 缓冲 = new StringBuilder("{");
    boolean 首个 = true;
    for (String 键 : 屏蔽键集) {
      if (键 == null || 键.trim().isEmpty()) {
        continue;
      }
      if (!首个) {
        缓冲.append(',');
      }
      首个 = false;
      缓冲.append(转义为Js字符串(键.trim())).append(":true");
    }
    缓冲.append('}');
    return 缓冲.toString();
  }


  /**
   * 构造注入到各脚本 IIFE 内部的公共工具函数，不向网页全局 window 暴露任何变量。
   */
  private static String 构建通用辅助脚本() {
    return """
      // 正向评价词库按优先级降序排列：前半段为满分最优档，后半段兼作“防全选一样”次优正向档
      var 评价词库 = [
        '非常优秀', '非常满意', '非常赞同', '完全同意', '完全符合', '非常符合', '非常称职', '完全满意',
        '十分满意', '特别满意', '很优秀', '很满意', '很赞同', '很符合', '很称职',
        '优秀', '最优', '非常好', '很好',
        '比较满意', '较满意', '比较赞同', '较赞同', '比较符合', '较符合', '基本符合', '比较称职', '较称职',
        '满意', '赞同', '同意', '符合', '称职', '良好', '较好', '好', '合格',
        '优', '良'
      ];

      // 仅允许精准或带序号/分值括号匹配的短词，防止松散子串匹配误伤非评价下拉框
      var 仅精准短词 = {
        '好': true, '符合': true, '同意': true, '赞同': true, '合格': true,
        '优': true, '良': true
      };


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
        if (标签 === 'IMG') {
          var 图文 = (节点.getAttribute && (节点.getAttribute('alt') || 节点.getAttribute('title')))
            || 节点.title || '';
          return 规范空白(图文);
        }
        return 规范空白(节点.textContent || '');
      }


      function 计算双段单向哈希(文本) {
        // 双 32 位 FNV-1a 单向摘要：抗碰撞且绝不向日志或内存泄露明文课程、教师或隐藏域参数
        var 串 = String(文本 || '');
        var 哈希甲 = 2166136261;
        var 哈希乙 = 3735928559;
        for (var 序号 = 0; 序号 < 串.length; 序号++) {
          var 码 = 串.charCodeAt(序号);
          哈希甲 ^= 码;
          哈希甲 = Math.imul ? Math.imul(哈希甲, 16777619) : ((哈希甲 * 16777619) >>> 0);
          哈希乙 ^= (码 + ((序号 + 1) * 31));
          哈希乙 = Math.imul ? Math.imul(哈希乙, 16777619) : ((哈希乙 * 16777619) >>> 0);
        }
        var 段甲 = ('00000000' + (哈希甲 >>> 0).toString(16)).slice(-8);
        var 段乙 = ('00000000' + (哈希乙 >>> 0).toString(16)).slice(-8);
        return 段甲 + 段乙;
      }


      function 提取稳定查询参数(原始查询) {
        var 串 = String(原始查询 || '').replace(/^\\?/, '');
        if (!串) {
          return '';
        }
        var 忽略键 = {
          't': true, '_': true, 'ts': true, 'time': true, 'timestamp': true,
          'rand': true, 'random': true, 'v': true, '_t': true, 'r': true,
          'nonce': true, 'date': true, 'datetime': true
        };
        var 片段表 = 串.split('&');
        var 保留对 = [];
        for (var 序号 = 0; 序号 < 片段表.length; 序号++) {
          var 项 = 片段表[序号];
          if (!项) {
            continue;
          }
          var 等号位 = 项.indexOf('=');
          var 键 = (等号位 >= 0 ? 项.slice(0, 等号位) : 项).trim();
          var 小写键 = 键.toLowerCase();
          if (!键 || 忽略键[小写键]) {
            continue;
          }
          保留对.push(项);
        }
        保留对.sort();
        return 保留对.join('&');
      }


      function 计算表单脱敏指纹(文档列表) {
        // 刻意不采样 body.textContent.slice(0,260)：
        // 1) 杜绝填分后页面“总分/已评数”动态刷新导致指纹突变；
        // 2) 杜绝页头长篇评教须知超过 260 字导致两门不同课程撞出同一指纹。
        var 路径片段 = [];
        var 特征源 = [];
        var 身份隐藏键正则 = /(kc|course|js|teacher|tea|fdy|dm|bh|id|pj|eval|task|bj|xnxq|skbj|jxb|dx|target|obj|gh)/i;
        var 动态隐藏排除正则 = /(viewstate|eventvalidation|csrf|token|sign|timestamp|score|total|zf|sum|count|num|flag)/i;
        var 动态分值文案正则 = /(总分|总计|合计|小计|已评|已答|已填|未填|剩余|当前得分|得分[:：]|\\d+(?:\\.\\d+)?\\s*分|\\d+\\s*\\/\\s*\\d+)/;
        var 静态对象特征正则 = /(课程|任课|授课|教师|老师|辅导员|班主任|教学班|评价对象|被评|考评对象)/;

        for (var 帧号 = 0; 帧号 < 文档列表.length; 帧号++) {
          var 项 = 文档列表[帧号];
          var 文档 = 项.文档;
          var 窗口 = 项.窗口;
          var 控件表 = 文档.querySelectorAll('input, select, textarea');
          if (!控件表 || 控件表.length === 0) {
            continue;
          }
          var 路径 = '';
          var 稳定查询 = '';
          try {
            路径 = (窗口.location && 窗口.location.pathname) ? String(窗口.location.pathname) : '';
            稳定查询 = 提取稳定查询参数(窗口.location ? 窗口.location.search : '');
          } catch (错误) {
            路径 = '';
            稳定查询 = '';
          }
          路径片段.push(路径 || 项.路径);

          // 1) 关键 hidden 域身份键值（只进单向哈希，绝不明文输出）
          var 隐藏身份表 = [];
          var 隐藏表 = 文档.querySelectorAll('input[type="hidden"]');
          for (var 隐号 = 0; 隐号 < 隐藏表.length && 隐藏身份表.length < 16; 隐号++) {
            var 隐框 = 隐藏表[隐号];
            var 隐键 = String(隐框.name || 隐框.id || '');
            var 隐值 = 规范空白(隐框.value || '');
            if (!隐键 || !隐值 || 隐值.length > 80) {
              continue;
            }
            if (身份隐藏键正则.test(隐键) && !动态隐藏排除正则.test(隐键)) {
              隐藏身份表.push(隐键 + '=' + 隐值);
            }
          }
          隐藏身份表.sort();

          // 2) 静态课程/教师对象标识与静态题干骨架（彻底滤除动态分值与计数）
          var 对象标识表 = [];
          var 题干骨架表 = [];
          var 候选文节点 = 文档.querySelectorAll('h1, h2, h3, h4, caption, legend, th, td, span, p, div, label');
          for (var 文号 = 0; 文号 < 候选文节点.length; 文号++) {
            var 节点 = 候选文节点[文号];
            if (!元素可见(节点, 窗口)) {
              continue;
            }
            if (节点.children && 节点.children.length > 2) {
              continue;
            }
            var 文 = 规范空白(节点.textContent || '');
            if (文.length < 2 || 文.length > 64) {
              continue;
            }
            if (动态分值文案正则.test(文)) {
              continue;
            }
            if (静态对象特征正则.test(文) && 对象标识表.length < 10) {
              对象标识表.push(文);
            } else if ((节点.tagName === 'TD' || 节点.tagName === 'TH')
                && 题干骨架表.length < 16
                && !/^[\\d.\\-~～至]+$/.test(文)) {
              题干骨架表.push(文.slice(0, 24));
            }
          }

          // 3) 控件结构骨架（绝不采集 .value / .checked）
          var 控件名表 = [];
          for (var 控号 = 0; 控号 < 控件表.length && 控件名表.length < 24; 控号++) {
            var 控 = 控件表[控号];
            if (!元素可见(控, 窗口)) {
              continue;
            }
            控件名表.push(
              (控.tagName || '') + ':' + String(控.type || '') + ':' + (控.name || 控.id || 控号)
            );
          }

          特征源.push(
            路径 + '?' + 稳定查询
            + '|T:' + String(文档.title || '')
            + '|H:' + 隐藏身份表.join('&')
            + '|O:' + 对象标识表.join(';')
            + '|Q:' + 题干骨架表.join(';')
            + '|C:' + 控件名表.join(',')
          );
        }

        var 主路径 = 路径片段.length > 0 ? 路径片段[路径片段.length - 1] : 'page';
        return 主路径 + '#' + 计算双段单向哈希(特征源.join('||'));
      }


      function 检测页面是否正在加载(文档列表) {
        var 加载文案正则 = /(正在加载|加载中|数据加载|正在查询|查询中|正在获取|请稍候|请稍等|loading)/i;
        for (var 帧号 = 0; 帧号 < 文档列表.length; 帧号++) {
          var 项 = 文档列表[帧号];
          var 文档 = 项.文档;
          var 窗口 = 项.窗口;
          try {
            if (文档 && (文档.readyState === 'loading' || 文档.readyState === 'interactive')) {
              return true;
            }
          } catch (忽略) {
          }
          var 提示表 = 文档.querySelectorAll('div, span, p, td');
          for (var 序号 = 0; 序号 < 提示表.length; 序号++) {
            var 节点 = 提示表[序号];
            if (节点.children && 节点.children.length > 2) {
              continue;
            }
            if (!元素可见(节点, 窗口)) {
              continue;
            }
            var 文 = 规范空白(节点.textContent || '');
            if (文.length > 0 && 文.length <= 28 && 加载文案正则.test(文)) {
              return true;
            }
          }
        }
        return false;
      }


      function 定位登录帧(文档列表) {
        var 登录按钮正则 = /^(?:登\\s*录|立\\s*即\\s*登\\s*录|学\\s*生\\s*登\\s*录|提\\s*交\\s*登\\s*录|确\\s*认\\s*登\\s*录)$/;
        for (var 帧号 = 0; 帧号 < 文档列表.length; 帧号++) {
          var 项 = 文档列表[帧号];
          var 窗口 = 项.窗口;
          var 文档 = 项.文档;

          var 假学号框 = 文档.querySelector('#username1');
          var 假密码框 = 文档.querySelector('#password1');
          var 真学号框 = 文档.querySelector('#username')
            || 文档.querySelector('input[name="username"]')
            || 文档.querySelector('input[name="yhmc"]')
            || 文档.querySelector('input[name="account"]')
            || 文档.querySelector('input[name="xh"]');
          var 真密码框 = 文档.querySelector('#password')
            || 文档.querySelector('input[type="password"]');

          // 若按常用 name 未命中，回退按占位词匹配可见账号输入框
          if (!真学号框) {
            var 文本输入表 = 文档.querySelectorAll('input');
            for (var 输号 = 0; 输号 < 文本输入表.length; 输号++) {
              var 框 = 文本输入表[输号];
              var 类型 = String(框.type || 'text').toLowerCase();
              if (类型 !== 'text' && 类型 !== '') {
                continue;
              }
              if (!元素可见(框, 窗口) || 框.disabled) {
                continue;
              }
              var 提示 = String(框.placeholder || '') + ' ' + String(框.name || '') + ' ' + String(框.id || '');
              if (/(学号|账号|用户名|user|login)/i.test(提示)) {
                真学号框 = 框;
                break;
              }
            }
          }

          var 有可见输入 = !!(
            (真学号框 && 元素可见(真学号框, 窗口))
            || (假学号框 && 元素可见(假学号框, 窗口))
            || (真密码框 && 元素可见(真密码框, 窗口))
            || (假密码框 && 元素可见(假密码框, 窗口))
          );
          if (!有可见输入 || (!真学号框 && !真密码框)) {
            continue;
          }

          // 不硬编码依赖 #login：依次查找 #login、submit 按钮与任意可见“登录”按钮
          var 登录按钮 = 文档.querySelector('#login');
          if (登录按钮 && !元素可见(登录按钮, 窗口)) {
            登录按钮 = null;
          }
          if (!登录按钮) {
            var 钮候选 = 文档.querySelectorAll(
              'button, input[type="submit"], input[type="button"], a, span[onclick], div[onclick]'
            );
            for (var 钮号 = 0; 钮号 < 钮候选.length; 钮号++) {
              var 钮 = 钮候选[钮号];
              if (!元素可见(钮, 窗口)) {
                continue;
              }
              var 钮文 = 提取节点文案(钮);
              var 钮型 = String(钮.type || '').toLowerCase();
              if (登录按钮正则.test(钮文) || 钮型 === 'submit') {
                登录按钮 = 钮;
                break;
              }
            }
          }

          if (登录按钮 || typeof 窗口.checkrand === 'function') {
            return {
              窗口: 窗口,
              文档: 文档,
              假学号框: 假学号框,
              假密码框: 假密码框,
              真学号框: 真学号框,
              真密码框: 真密码框,
              登录按钮: 登录按钮
            };
          }
        }
        return null;
      }


      function 检测登录页验证码状态(目标窗, 目标文) {
        // 同时兼容 6063（isxzyzm / #randpic1 / #randnumber）与 6062（yzmbt / #hid_flag / #randpic / #randnumber1 / 短信弹窗）
        var 标志6063开启 = 目标窗.isxzyzm === true
          || 目标窗.isxzyzm === 'true'
          || 目标窗.isxzyzm === 1;
        var 标志6062开启 = 目标窗.yzmbt === '1'
          || 目标窗.yzmbt === 1
          || 目标窗.yzmbt === true;

        var 隐藏免验标志 = 目标文.querySelector('#hid_flag');
        var 标志6062取消免验 = !!(隐藏免验标志 && String(隐藏免验标志.value || '').trim() !== '1');

        var 验图容器 = 目标文.querySelector('#randpic1');
        var 验图本体 = 目标文.querySelector('#randpic');
        var 验框 = 目标文.querySelector('#randnumber');
        var 假验框 = 目标文.querySelector('#randnumber1');

        var 验图可见 = !!(验图容器 && 元素可见(验图容器, 目标窗))
          || !!(验图本体 && 元素可见(验图本体, 目标窗));
        var 验框可见 = !!(验框 && !验框.disabled && 元素可见(验框, 目标窗));
        var 假验框可用 = !!(假验框 && !假验框.disabled && 元素可见(假验框, 目标窗)
          && String(假验框.className || '').indexOf('txDisable') === -1);

        // 6062 status 505 会弹出 ymPrompt 短信验证码层，同样属于验证码人工红线
        var 短信验证窗 = 目标文.querySelector('#ym-window');
        var 短信窗可见 = !!(短信验证窗 && 元素可见(短信验证窗, 目标窗)
          && 规范空白(短信验证窗.textContent || '').indexOf('验证码') !== -1);

        var 全部帧 = 收集同源文档(目标窗, 3);
        var 含短信帧 = false;
        for (var 序号 = 0; 序号 < 全部帧.length; 序号++) {
          try {
            var 帧址 = String((全部帧[序号].窗口.location && 全部帧[序号].窗口.location.pathname) || '');
            if (帧址.indexOf('LoginBar_Message') !== -1) {
              含短信帧 = true;
              break;
            }
          } catch (忽略) {
          }
        }

        if (短信窗可见 || 含短信帧) {
          return { 需要验证码: true, 类型: '短信验证码' };
        }
        if (标志6063开启 || 标志6062开启 || 标志6062取消免验 || 验图可见 || 验框可见 || 假验框可用) {
          return { 需要验证码: true, 类型: '图形验证码' };
        }
        return { 需要验证码: false, 类型: '' };
      }


      function 提取登录页状态信息(目标文) {
        var 提示节点 = 目标文.querySelector('#msg')
          || 目标文.querySelector('label[name="msg"]')
          || 目标文.querySelector('#errorMsg');
        var 提示文 = 提示节点 ? 规范空白(提示节点.textContent || '') : '';
        var 正在登录中 = 提示文.indexOf('正在登录') !== -1 || 提示文.indexOf('登录中') !== -1;
        var 报错文案 = (!提示文 || 正在登录中) ? '' : 提示文;
        return { 正在登录中: 正在登录中, 报错文案: 报错文案 };
      }


      function 清洗评价核心词(原始文本) {
        var 文本 = String(原始文本 || '').replace(/\\s+/g, '');
        if (!文本) {
          return '';
        }
        // 剥离“A. / 1、 / (1)”等序号前缀与“(10分)”等分值括号，便于匹配真实语义
        文本 = 文本.replace(/^(?:[A-Za-z0-9]+[\\.、:：\\)）]|[(（][A-Za-z0-9]+[)）])+/, '');
        文本 = 文本.replace(/(?:[(（][^()（）]*[)）])+$/, '');
        return 文本;
      }


      function 提取字母等级(原始文本) {
        var 紧凑 = String(原始文本 || '').replace(/\\s+/g, '');
        var 匹配 = /^([A-Ea-e])(?:等|级)?(?:[(（][^()（）]*[)）])?$/.exec(紧凑);
        return 匹配 ? 匹配[1].toUpperCase() : '';
      }


      function 判定是中性兜底词(原始文本) {
        var 核心 = 清洗评价核心词(原始文本);
        return 核心 === '一般' || 核心 === '中等' || 核心 === '中';
      }


      function 计算评价优先级(原始文本) {
        var 文本 = String(原始文本 || '').replace(/\\s+/g, '');
        if (!文本 || 文本.indexOf('请选择') !== -1 || /^[-—_=]+$/.test(文本)) {
          return -1;
        }
        // 严守否定与低分拦截，防止“不满意/不赞同/不符合/不称职/较差”被正向词误命中
        if (/[不差劣低弱未无否]/.test(文本)) {
          return -1;
        }
        // 放行“非常”，拦截“非优秀/非称职”等否定前缀
        if (文本.replace(/非常/g, '').indexOf('非') !== -1) {
          return -1;
        }

        var 核心 = 清洗评价核心词(文本);
        for (var 精准序号 = 0; 精准序号 < 评价词库.length; 精准序号++) {
          var 标准词 = 评价词库[精准序号];
          if (文本 === 标准词 || 核心 === 标准词) {
            return 1000 - 精准序号;
          }
        }

        for (var 包含序号 = 0; 包含序号 < 评价词库.length; 包含序号++) {
          var 词 = 评价词库[包含序号];
          if (仅精准短词[词]) {
            // 短词禁止松散包含，防误伤“优先/优化/正好/合适”等非评价控件
            continue;
          }
          if (核心.indexOf(词) !== -1 || 文本.indexOf(词) !== -1) {
            return 500 - 包含序号;
          }
        }
        return -1;
      }


      function 判定同组支持字母等级(文案列表) {
        var 有A = false;
        var 有B或C = false;
        for (var 序号 = 0; 序号 < 文案列表.length; 序号++) {
          var 等级 = 提取字母等级(文案列表[序号]);
          if (等级 === 'A') {
            有A = true;
          } else if (等级 === 'B' || 等级 === 'C') {
            有B或C = true;
          }
        }
        return 有A && 有B或C;
      }


      function 计算组内评价分(原始文本, 启用字母等级) {
        var 基础分 = 计算评价优先级(原始文本);
        if (基础分 > 0) {
          return 基础分;
        }
        if (启用字母等级) {
          var 字母 = 提取字母等级(原始文本);
          if (字母 === 'A') {
            return 420;
          }
          if (字母 === 'B') {
            return 320;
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


      function 获取单元格跨度数(单元格, 属性名) {
        if (!单元格) {
          return 1;
        }
        var 直接属性 = 属性名 === 'colspan' ? 单元格.colSpan : 单元格.rowSpan;
        var 特性值 = 单元格.getAttribute ? 单元格.getAttribute(属性名) : null;
        var 数值 = parseInt(特性值 || 直接属性 || '1', 10);
        return (!isNaN(数值) && 数值 > 0 && 数值 <= 30) ? 数值 : 1;
      }


      function 获取本表直接行(表格节点) {
        var 行集合 = [];
        if (!表格节点 || !表格节点.children) {
          return 行集合;
        }
        // 只采集当前表的直接行，避免把嵌套子表的行混进来错乱列号
        for (var 序号 = 0; 序号 < 表格节点.children.length; 序号++) {
          var 子节点 = 表格节点.children[序号];
          var 标签 = (子节点.tagName || '').toUpperCase();
          if (标签 === 'TR') {
            行集合.push(子节点);
          } else if (标签 === 'THEAD' || 标签 === 'TBODY' || 标签 === 'TFOOT') {
            var 段内子项 = 子节点.children || [];
            for (var 段号 = 0; 段号 < 段内子项.length; 段号++) {
              if ((段内子项[段号].tagName || '').toUpperCase() === 'TR') {
                行集合.push(段内子项[段号]);
              }
            }
          }
        }
        return 行集合;
      }


      function 提取表格列头文本(目标节点) {
        var 单元格 = 查找祖先标签(目标节点, 'TD') || 查找祖先标签(目标节点, 'TH');
        var 所在行 = 查找祖先标签(目标节点, 'TR');
        var 所在表 = 查找祖先标签(目标节点, 'TABLE');
        if (!单元格 || !所在行 || !所在表) {
          return '';
        }

        var 全部行 = 获取本表直接行(所在表);
        if (全部行.length === 0 || 全部行.length > 260) {
          return '';
        }

        var 占用网格 = {};
        var 列头映射 = {};
        var 目标列 = -1;

        for (var 行号 = 0; 行号 < 全部行.length; 行号++) {
          var 当前行 = 全部行[行号];
          if (!占用网格[行号]) {
            占用网格[行号] = {};
          }
          var 行内格 = [];
          var 子列表 = 当前行.children || [];
          var 含Th = false;
          for (var 格号 = 0; 格号 < 子列表.length; 格号++) {
            var 子标签 = (子列表[格号].tagName || '').toUpperCase();
            if (子标签 === 'TD' || 子标签 === 'TH') {
              行内格.push(子列表[格号]);
              if (子标签 === 'TH') {
                含Th = true;
              }
            }
          }

          var 在Thead内 = !!(当前行.parentElement
            && (当前行.parentElement.tagName || '').toUpperCase() === 'THEAD');
          var 行不含控件 = !当前行.querySelector('input, select, textarea');
          var 是表头行 = 在Thead内 || 含Th || (行号 <= 1 && 行不含控件);

          var 当前列 = 0;
          for (var 索引 = 0; 索引 < 行内格.length; 索引++) {
            var 格 = 行内格[索引];
            while (占用网格[行号][当前列]) {
              当前列++;
            }
            var 跨列 = 获取单元格跨度数(格, 'colspan');
            var 跨行 = 获取单元格跨度数(格, 'rowspan');

            for (var 填行 = 0; 填行 < 跨行; 填行++) {
              var 绝对行 = 行号 + 填行;
              if (!占用网格[绝对行]) {
                占用网格[绝对行] = {};
              }
              for (var 填列 = 0; 填列 < 跨列; 填列++) {
                占用网格[绝对行][当前列 + 填列] = true;
              }
            }

            if (是表头行) {
              var 头文案 = 规范空白(格.textContent || '');
              if (头文案) {
                for (var 写列 = 0; 写列 < 跨列; 写列++) {
                  列头映射[当前列 + 写列] = 头文案;
                }
              }
            }

            if (格 === 单元格) {
              目标列 = 当前列;
            }
            当前列 += 跨列;
          }

          if (目标列 >= 0) {
            break;
          }
        }

        if (目标列 < 0) {
          return '';
        }
        return 列头映射[目标列] || '';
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

        var 辅助属性 = 单选节点.title
          || (单选节点.getAttribute && 单选节点.getAttribute('data-label'))
          || (单选节点.getAttribute && 单选节点.getAttribute('aria-label'))
          || '';
        var 清洗辅助 = 规范空白(辅助属性);
        if (清洗辅助) {
          return 清洗辅助;
        }

        // 矩阵量表兜底：单元格内仅有单选框无紧邻文字时，回查同表对应列头文字（支持 colspan/rowspan）
        var 列头文本 = 提取表格列头文本(单选节点);
        if (列头文本) {
          return 列头文本;
        }

        return 规范空白(单选节点.value || '');
      }


      function 定位保存按钮(文档列表) {
        var 排除词 = [
          '清空', '重置', '检索', '查询', '搜索', '限未提交',
          '取消', '返回', '关闭', '删除', '退出', '登录', '暂存'
        ];
        var 优先提交词 = [
          '提交', '提交评价', '提交评教', '提交考评', '提交结果',
          '确定提交', '确认提交', '确认并提交', '保存并提交', '提交并保存', '确定保存并提交'
        ];
        var 精准保存词 = [
          '保存', '保存评价', '保存评教', '保存考评', '确认保存', '确定保存'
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
            if (优先提交词.indexOf(紧凑文案) !== -1) {
              得分 = 110;
            } else if (精准保存词.indexOf(紧凑文案) !== -1) {
              得分 = 100;
            } else {
              var 标识 = String(按钮.id || '') + ' ' + String(按钮.name || '');
              var 是保存标识 = /(?:^|[_\\s-])(btnSave|btnSubmit|save|tijiao|submit)(?:$|[_\\s-]|btn)/i.test(标识)
                || String(按钮.name || '') === 'btnSave';
              var 含风险标识 = /(cancel|reset|clear|search|query|login|back|close|temp)/i.test(标识);
              if (是保存标识 && !含风险标识) {
                得分 = 50;
              }
            }

            if (得分 > 最佳分) {
              最佳分 = 得分;
              最佳候选 = { 按钮: 按钮, 文案: 文案 || String(按钮.name || 按钮.id || '提交') };
            }
          }
        }
        return 最佳候选;
      }
      """;
  }


  /**
   * 生成青果 6062 / 6063 及通用校园站自动登录脚本：去 #login 硬编码，严格执行全量验证码合规门禁。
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
      var 登录帧 = 定位登录帧(文档列表);

      if (!登录帧) {
        return JSON.stringify({
          阶段: '登录',
          状态: '非登录页',
          消息: '当前页面已经不是登录页啦，可能已经登录过了'
        });
      }

      var 目标窗 = 登录帧.窗口;
      var 目标文 = 登录帧.文档;
      var 假学号框 = 登录帧.假学号框;
      var 假密码框 = 登录帧.假密码框;
      var 真学号框 = 登录帧.真学号框;
      var 真密码框 = 登录帧.真密码框;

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
        // 6062 教务登录页通过 checkpwd 计算密码复杂度隐藏域，提前触发可避免校验遗漏
        if (typeof 目标窗.checkpwd === 'function') {
          try {
            目标窗.checkpwd(真密码框);
          } catch (忽略) {
          }
        }
      }

      // 显式合规门禁：同时覆盖 6062 与 6063 的图形/短信验证码，一旦触发立刻中止自动提交
      var 验证码检测 = 检测登录页验证码状态(目标窗, 目标文);
      if (验证码检测.需要验证码) {
        return JSON.stringify({
          阶段: '登录',
          状态: '需要验证码',
          验证码类型: 验证码检测.类型,
          消息: '页面出现了' + 验证码检测.类型 + '，请在下面网页里亲自填完再点登录哦～'
        });
      }

      var 登录状态 = 提取登录页状态信息(目标文);
      var 登录按钮 = 登录帧.登录按钮;
      if (登录状态.正在登录中 && 登录按钮 && 登录按钮.disabled) {
        return JSON.stringify({
          阶段: '登录',
          状态: '登录中',
          消息: '学校服务器正在校验登录，稍等一秒...'
        });
      }

      // 仅在平台默认免验证码态执行提交
      if (typeof 目标窗.checkrand === 'function') {
        目标窗.checkrand();
      } else if (登录按钮 && typeof 登录按钮.click === 'function') {
        登录按钮.click();
      }

      return JSON.stringify({
        阶段: '登录',
        状态: '已提交',
        消息: '已经帮你填好学号密码并尝试登录啦'
      });
    })();
    """
            .replace("__ACCOUNT__", 转义学号)
            .replace("__PASSWORD__", 转义密码);
  }


  /**
   * 生成只读登录结果快速探测脚本：
   * 去 #login 硬编码；识别白屏加载中（不误判已登录）；抢在 6063 三秒清空前快捕 #msg 报错与验证码。
   */
  public static String 生成登录结果检查脚本() {
    return "(function() {\n"
        + 构建通用辅助脚本()
        + """
      var 文档列表 = 收集同源文档(window, 5);
      var 登录帧 = 定位登录帧(文档列表);

      if (!登录帧) {
        var 正在加载 = 检测页面是否正在加载(文档列表);
        var 有实质内容 = false;
        for (var 检号 = 0; 检号 < 文档列表.length; 检号++) {
          var 检文 = 文档列表[检号].文档;
          var 文本长 = 规范空白((检文.body && 检文.body.textContent) ? 检文.body.textContent : '').length;
          if (文本长 >= 4 || 检文.querySelector('a, button, table, input, select, iframe, frame')) {
            有实质内容 = true;
            break;
          }
        }
        if (正在加载 || !有实质内容) {
          return JSON.stringify({
            状态: '加载中',
            报错文案: '',
            消息: '网页正在加载渲染中，请稍候...'
          });
        }
        return JSON.stringify({
          状态: '已登录',
          报错文案: '',
          消息: '已成功离开登录页，正在进入业务页面...'
        });
      }

      var 目标窗 = 登录帧.窗口;
      var 目标文 = 登录帧.文档;
      var 验证码检测 = 检测登录页验证码状态(目标窗, 目标文);
      var 提示信息 = 提取登录页状态信息(目标文);

      if (验证码检测.需要验证码) {
        return JSON.stringify({
          状态: '需要验证码',
          报错文案: 提示信息.报错文案,
          验证码类型: 验证码检测.类型,
          消息: '登录触发了' + 验证码检测.类型 + '，请在下方网页亲自完成验证后继续哦～'
        });
      }

      if (提示信息.报错文案) {
        return JSON.stringify({
          状态: '登录失败',
          报错文案: 提示信息.报错文案,
          消息: '登录未通过：' + 提示信息.报错文案
        });
      }

      return JSON.stringify({
        状态: 提示信息.正在登录中 ? '登录中' : '在登录页',
        报错文案: '',
        消息: 提示信息.正在登录中 ? '学校系统正在校验登录...' : '仍在登录页等待跳转...'
      });
    })();
    """;
  }


  /**
   * 兼容 v1.0 调用签名：默认执行辅导员考评页导航。
   */
  public static String 生成导航到考评页脚本() {
    return 生成导航脚本(场景_辅导员打分, "", Collections.emptySet());
  }


  /**
   * 兼容 v2.0 调用签名：默认无刚提交指纹且无菜单冷却屏蔽。
   */
  public static String 生成导航脚本(String 目标场景) {
    return 生成导航脚本(目标场景, "", Collections.emptySet());
  }


  /**
   * 生成双场景防假通关智能导航脚本：
   * - 同屏多帧且存在其他待评项时，优先跳过刚提交指纹直接点开下一项；
   * - 严禁凭“限未提交”筛选条瞬间判空，显式上报文档就绪与明确空态文案供连续稳定确认；
   * - 支持菜单冷却键屏蔽，防止左侧常驻菜单重复点击冲断右侧慢加载 iframe。
   */
  public static String 生成导航脚本(
      String 目标场景,
      String 刚提交指纹,
      Set<String> 屏蔽菜单键集
  ) {
    String 规范场景 = 场景_老师评教.equals(目标场景) ? 场景_老师评教 : 场景_辅导员打分;
    String 转义刚提交指纹 = 转义为Js字符串(刚提交指纹 == null ? "" : 刚提交指纹.trim());
    String 屏蔽菜单字面量 = 构建屏蔽键对象字面量(屏蔽菜单键集);

    return "(function() {\n"
        + 构建通用辅助脚本()
        + """
      var 目标场景 = __SCENE__;
      var 刚提交指纹 = __LAST_SUBMITTED_FP__;
      var 屏蔽菜单表 = __BLOCKED_MENUS__;
      var 是老师评教 = 目标场景 === 'teacher';
      var 文档列表 = 收集同源文档(window, 5);
      var 区间正则 = /(\\d+(?:\\.\\d+)?)\\s*[-~～至]\\s*(\\d+(?:\\.\\d+)?)/;
      var 正在加载 = 检测页面是否正在加载(文档列表);


      function 脱敏短名(原始文) {
        var 清理 = 规范空白(原始文 || '').replace(/\\d{5,}/g, '');
        清理 = 规范空白(清理);
        if (清理.length > 18) {
          return 清理.slice(0, 18) + '...';
        }
        return 清理;
      }


      function 探测文档打分表信息(帧项) {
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
          if (短文.indexOf('考评辅导员') !== -1
              || 短文.indexOf('教学质量评价') !== -1
              || 短文.indexOf('课堂教学评价') !== -1
              || 短文.indexOf('评价指标') !== -1) {
            含考评标题 = true;
          }
        }

        var 可填数字框数 = 0;
        var 输入表 = 文档.querySelectorAll('input');
        for (var 输号 = 0; 输号 < 输入表.length; 输号++) {
          var 框 = 输入表[输号];
          var 类型 = String(框.type || 'text').toLowerCase();
          if ((类型 !== 'text' && 类型 !== 'number' && 类型 !== '')
              || 框.disabled || 框.readOnly || !元素可见(框, 窗口)) {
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

        var 评价下拉数 = 0;
        var 下拉表 = 文档.querySelectorAll('select');
        for (var 下号 = 0; 下号 < 下拉表.length; 下号++) {
          var 下拉 = 下拉表[下号];
          if (下拉.disabled || !元素可见(下拉, 窗口)) {
            continue;
          }
          var 选项表 = 下拉.options || [];
          var 选项文案 = [];
          for (var 采号 = 0; 采号 < 选项表.length; 采号++) {
            选项文案.push(选项表[采号].textContent || 选项表[采号].label || '');
          }
          var 支持字母 = 判定同组支持字母等级(选项文案);
          for (var 选号 = 0; 选号 < 选项文案.length; 选号++) {
            if (计算组内评价分(选项文案[选号], 支持字母) > 0) {
              评价下拉数++;
              break;
            }
          }
        }

        var 单选分组 = {};
        var 组名表 = [];
        var 单选表 = 文档.querySelectorAll('input[type="radio"]');
        for (var 单号 = 0; 单号 < 单选表.length; 单号++) {
          var 单选 = 单选表[单号];
          if (单选.disabled || !单选.name || !元素可见(单选, 窗口)) {
            continue;
          }
          if (!单选分组[单选.name]) {
            单选分组[单选.name] = [];
            组名表.push(单选.name);
          }
          单选分组[单选.name].push(提取单选标签文本(单选, 文档));
        }

        var 评价单选组数 = 0;
        for (var 组号 = 0; 组号 < 组名表.length; 组号++) {
          var 组文案 = 单选分组[组名表[组号]];
          var 组支持字母 = 判定同组支持字母等级(组文案);
          for (var 项号 = 0; 项号 < 组文案.length; 项号++) {
            if (计算组内评价分(组文案[项号], 组支持字母) > 0) {
              评价单选组数++;
              break;
            }
          }
        }

        var 可编辑控件数 = 可填数字框数 + 评价下拉数 + 评价单选组数;
        var 是打分表 = 可填数字框数 >= 1
          || 评价下拉数 >= 2
          || (含分值表头 && 评价下拉数 >= 1)
          || 评价单选组数 >= 2
          || (含考评标题 && 可编辑控件数 >= 1);

        return { 是打分表: 是打分表, 可编辑控件数: 可编辑控件数 };
      }


      function 扫描待评列表() {
        var 识别到列表页 = false;
        var 明确空态文案 = false;
        var 已评行数 = 0;
        var 待评列表 = [];
        var 明确空态正则 = /(暂无待评|没有待评|暂无数据|无待评课程|无未评课程|已全部评价|已全部评教|已全部考评|已全部完成|暂无记录|没有符合条件|无记录|没有需要评价)/;

        var 操作精准词 = 是老师评教
          ? {
              '评价': true, '去评价': true, '开始评价': true, '立即评价': true,
              '进行评价': true, '进入评价': true, '评教': true, '去评教': true,
              '开始评教': true, '立即评教': true, '未评': true, '未评价': true,
              '未提交': true, '进入': true, '填写': true, '打分': true
            }
          : {
              '考评': true, '去考评': true, '开始考评': true, '立即考评': true,
              '进行考评': true, '进入考评': true, '评价': true, '去评价': true,
              '进行评价': true, '进入评价': true, '打分': true, '未考评': true,
              '未评': true, '未提交': true, '进入': true
            };
        var 对象列正则 = 是老师评教
          ? /(课程名称|课程|任课教师|授课教师|教师姓名|教学班)/
          : /(辅导员|班主任|考评对象|被考评人|评价对象|教师姓名)/;
        var 操作列正则 = /(操作|评价|考评|打分|状态|是否提交)/;

        for (var 帧号 = 0; 帧号 < 文档列表.length; 帧号++) {
          var 项 = 文档列表[帧号];
          var 文档 = 项.文档;
          var 窗口 = 项.窗口;

          var 帧全文 = 规范空白((文档.body && 文档.body.textContent) ? 文档.body.textContent : '');
          if (明确空态正则.test(帧全文)) {
            明确空态文案 = true;
            识别到列表页 = true;
          }

          var 表格集合 = 文档.querySelectorAll('table');
          for (var 表号 = 0; 表号 < 表格集合.length; 表号++) {
            var 表格 = 表格集合[表号];
            if (!元素可见(表格, 窗口)) {
              continue;
            }
            var 全部行 = 获取本表直接行(表格);
            var 含对象列 = false;
            var 含操作列 = false;

            for (var 头行号 = 0; 头行号 < 全部行.length && 头行号 < 2; 头行号++) {
              var 头格 = 全部行[头行号].querySelectorAll('th, td');
              for (var 格号 = 0; 格号 < 头格.length; 格号++) {
                var 头文 = 规范空白(头格[格号].textContent || '');
                if (头文.length > 20) {
                  continue;
                }
                if (对象列正则.test(头文)) {
                  含对象列 = true;
                }
                if (操作列正则.test(头文)) {
                  含操作列 = true;
                }
              }
            }

            if (!(含对象列 && 含操作列)) {
              continue;
            }
            识别到列表页 = true;

            for (var 行号 = 0; 行号 < 全部行.length; 行号++) {
              var 行 = 全部行[行号];
              if (!元素可见(行, 窗口)) {
                continue;
              }
              if (行.querySelector('th')) {
                continue;
              }
              var 行文本 = 规范空白(行.textContent || '');
              if (明确空态正则.test(行文本)) {
                明确空态文案 = true;
                continue;
              }
              var 行已评 = /(已提交|已评价|已考评|已完成)/.test(行文本)
                && !/(未提交|未评价|未考评|未评)/.test(行文本);
              if (行已评) {
                已评行数++;
                continue;
              }

              // 补全 td[onclick] / img[onclick] / span[onclick] 等青果老旧点击载体
              var 操作候选 = 行.querySelectorAll(
                'a, button, input[type="button"], input[type="submit"], span[onclick], div[onclick], td[onclick], img[onclick], [onclick]'
              );
              // 同行内优先取最右侧的操作按钮，契合青果表格最右列放「评价/考评」的习惯
              var 选中按钮 = null;
              for (var 钮号 = 0; 钮号 < 操作候选.length; 钮号++) {
                var 钮 = 操作候选[钮号];
                if (钮.disabled || !元素可见(钮, 窗口)) {
                  continue;
                }
                var 紧凑文 = 提取节点文案(钮).replace(/\\s+/g, '');
                if (操作精准词[紧凑文]) {
                  选中按钮 = 钮;
                }
              }

              if (选中按钮) {
                var 条目名 = '';
                var 单元格表 = 行.children || [];
                for (var 格索引 = 0; 格索引 < 单元格表.length; 格索引++) {
                  var 格文 = 规范空白(单元格表[格索引].textContent || '');
                  if (!格文 || /^\\d+$/.test(格文) || 操作精准词[格文.replace(/\\s+/g, '')]) {
                    continue;
                  }
                  if (/^(未提交|未评价|未考评|已提交|已评价|已考评|查看|操作)$/.test(格文)) {
                    continue;
                  }
                  条目名 = 脱敏短名(格文);
                  if (条目名) {
                    break;
                  }
                }
                待评列表.push({ 按钮: 选中按钮, 名称: 条目名 });
              }
            }
          }
        }

        return {
          识别到列表页: 识别到列表页,
          明确空态文案: 明确空态文案,
          已评行数: 已评行数,
          待评列表: 待评列表
        };
      }


      function 查找最佳可点击节点(匹配判定函数) {
        var 最佳节点 = null;
        var 最佳可交互 = false;
        var 最佳文本长 = 99999;
        var 最佳子节点数 = 99999;

        for (var 帧号 = 0; 帧号 < 文档列表.length; 帧号++) {
          var 项 = 文档列表[帧号];
          var 候选表 = 项.文档.querySelectorAll(
            'a, button, li, span, div, td, h3, h4, p, input[type="button"], input[type="submit"], [onclick]'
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
            var 标签 = (节点.tagName || '').toUpperCase();
            var 可交互 = 标签 === 'A' || 标签 === 'BUTTON' || 标签 === 'INPUT'
              || (节点.getAttribute && 节点.getAttribute('onclick') !== null);
            var 子数 = 节点.children ? 节点.children.length : 0;

            var 更好 = false;
            if (!最佳节点) {
              更好 = true;
            } else if (子数 < 最佳子节点数 && !(最佳可交互 && !可交互 && 最佳子节点数 <= 2)) {
              更好 = true;
            } else if (子数 === 最佳子节点数) {
              if (可交互 && !最佳可交互) {
                更好 = true;
              } else if (可交互 === 最佳可交互 && 文案.length < 最佳文本长) {
                更好 = true;
              }
            } else if (可交互 && !最佳可交互 && 子数 <= 2 && 文案.length <= 最佳文本长 + 20) {
              更好 = true;
            }

            if (更好) {
              最佳子节点数 = 子数;
              最佳文本长 = 文案.length;
              最佳可交互 = 可交互;
              最佳节点 = 节点;
            }
          }
        }
        return 最佳节点;
      }


      function 尝试点击受限流菜单(菜单键, 目标节点, 成功状态, 成功消息) {
        if (!目标节点) {
          return null;
        }
        if (屏蔽菜单表[菜单键]) {
          return JSON.stringify({
            状态: '菜单冷却等待',
            菜单键: 菜单键,
            消息: '已点击过该入口，静静等待学校右侧页面加载...'
          });
        }
        目标节点.click();
        return JSON.stringify({
          状态: 成功状态,
          菜单键: 菜单键,
          消息: 成功消息
        });
      }


      // 同步扫描打分表与待评列表，消除“多帧同屏旧表压死新列表”导致的提前假通关
      var 当前表命中 = false;
      var 总可编辑数 = 0;
      for (var 判号 = 0; 判号 < 文档列表.length; 判号++) {
        var 表探 = 探测文档打分表信息(文档列表[判号]);
        if (表探.是打分表) {
          当前表命中 = true;
          总可编辑数 += 表探.可编辑控件数;
        }
      }
      var 当前指纹 = 当前表命中 ? 计算表单脱敏指纹(文档列表) : '';
      var 是刚提交旧表 = !!(当前表命中 && 刚提交指纹 && 当前指纹 === 刚提交指纹);
      var 列表状态 = 扫描待评列表();

      // ① 若当前已打开一张“非刚提交旧表”的可编辑打分表，直接进打分阶段
      if (当前表命中 && !是刚提交旧表 && 总可编辑数 > 0) {
        return JSON.stringify({
          状态: 是老师评教 ? '已在评教页' : '已在考评页',
          表单指纹: 当前指纹,
          可编辑控件数: 总可编辑数,
          同屏待评数: 列表状态.待评列表.length,
          消息: 是老师评教
            ? '已经打开评教表啦，准备自动打分！'
            : '已经打开辅导员考评表啦，准备自动打分！'
        });
      }

      // ② 若待评列表存在未评项（含同屏多帧旧表未关的情况），立刻优先点开第一项未评
      if (列表状态.待评列表.length > 0) {
        var 首项 = 列表状态.待评列表[0];
        首项.按钮.click();
        var 条目提示 = 首项.名称
          ? ('《' + 首项.名称 + '》')
          : (是老师评教 ? '第一门待评课' : '第一条待考评项');
        return JSON.stringify({
          状态: 是老师评教 ? '已点课程评价' : '已点考评项',
          剩余门数: 列表状态.待评列表.length,
          课程名: 首项.名称 || '',
          消息: '正在打开 ' + 条目提示 + '（还剩 ' + 列表状态.待评列表.length + ' 项待评）...'
        });
      }

      // ③ 若仍停在刚提交完的旧表上且同屏没有其他未评项：绝不直接宣称通关，先尝试点返回/继续，否则上报留驻态
      if (是刚提交旧表) {
        var 离表按钮 = 查找最佳可点击节点(function(文案) {
          var 紧凑 = 文案.replace(/\\s+/g, '');
          return 紧凑 === '下一门' || 紧凑 === '下一课程' || 紧凑 === '继续评价'
            || 紧凑 === '继续评教' || 紧凑 === '返回列表' || 紧凑 === '返回评教列表'
            || 紧凑 === '返回考评列表';
        });
        var 离表结果 = 尝试点击受限流菜单(
          'menu:返回列表',
          离表按钮,
          '已点返回列表',
          '已点击返回列表，继续检查下一项...'
        );
        if (离表结果) {
          return 离表结果;
        }
        return JSON.stringify({
          状态: '刚提交表未离开',
          表单指纹: 当前指纹,
          可编辑控件数: 总可编辑数,
          同屏有列表: 列表状态.识别到列表页,
          明确空态文案: 列表状态.明确空态文案,
          文档全部就绪: !正在加载,
          消息: '上一项已提交，正在等待学校页面返回或刷新...'
        });
      }

      // ④ 列表页已无未评项：若页面仍在加载则返回等待加载，否则上报全部评完并附稳定确认元数据
      if (列表状态.识别到列表页) {
        if (正在加载) {
          return JSON.stringify({
            状态: '等待加载',
            消息: '待评列表正在加载数据，稍等一秒...'
          });
        }
        return JSON.stringify({
          状态: '全部评完',
          剩余门数: 0,
          课程名: '',
          文档全部就绪: true,
          明确空态文案: 列表状态.明确空态文案,
          已评行数: 列表状态.已评行数,
          消息: 是老师评教
            ? '🎉 全部课程都评完啦！没有剩下的待评课程了～'
            : '🎉 全部辅导员考评都完成啦！'
        });
      }

      // ⑤ 门户磁贴与侧边/顶部/同源 iframe 菜单寻路（接入冷却屏蔽，绝不冲断慢加载右侧页）
      if (是老师评教) {
        var 评教入口 = 查找最佳可点击节点(function(文案) {
          var 紧凑 = 文案.replace(/\\s+/g, '');
          if (紧凑 === '教学评价' || 紧凑 === '学生评教' || 紧凑 === '网上评教'
              || 紧凑 === '课程评价' || 紧凑 === '学生教学评价' || 紧凑 === '教学质量评价') {
            return true;
          }
          return 紧凑.length <= 36
            && (紧凑.indexOf('教学评价') !== -1
                || 紧凑.indexOf('网上评教') !== -1
                || 紧凑.indexOf('线上问卷调查和教学评价表') !== -1);
        });
        var 评教点结果 = 尝试点击受限流菜单(
          'menu:教学评价',
          评教入口,
          '已点教学评价',
          '正在进入「教学评价」待评课程列表...'
        );
        if (评教点结果) {
          return 评教点结果;
        }

        var 教学评估父菜单 = 查找最佳可点击节点(function(文案) {
          var 紧凑 = 文案.replace(/\\s+/g, '');
          return 紧凑 === '教学评估' || 紧凑 === '评教管理' || 紧凑 === '质量评价';
        });
        var 父菜单点结果 = 尝试点击受限流菜单(
          'menu:教学评估',
          教学评估父菜单,
          '已点教学评价',
          '已展开评教菜单，正在定位「教学评价」入口...'
        );
        if (父菜单点结果) {
          return 父菜单点结果;
        }
      } else {
        var 考评入口 = 查找最佳可点击节点(function(文案) {
          var 紧凑 = 文案.replace(/\\s+/g, '');
          return 紧凑.length <= 24
            && (紧凑.indexOf('辅导员考评') !== -1
                || 紧凑.indexOf('考评辅导员') !== -1
                || 紧凑.indexOf('辅导员评价') !== -1
                || 紧凑.indexOf('辅导员测评') !== -1);
        });
        var 考评点结果 = 尝试点击受限流菜单(
          'menu:辅导员考评',
          考评入口,
          '已点辅导员考评',
          '正在进入「辅导员考评」页面...'
        );
        if (考评点结果) {
          return 考评点结果;
        }
      }

      // ⑥ 主控菜单入口（两场景通用，同样受冷却限制）
      var 主控入口 = 查找最佳可点击节点(function(文案) {
        var 紧凑 = 文案.replace(/\\s+/g, '');
        return 紧凑 === '主控' || 紧凑 === '主控台';
      });
      var 主控点结果 = 尝试点击受限流菜单(
        'menu:主控',
        主控入口,
        '已点主控',
        '已打开「主控」菜单，正在找目标入口...'
      );
      if (主控点结果) {
        return 主控点结果;
      }

      // ⑦ 提交后的继续/返回列表按钮兜底
      var 继续或返回按钮 = 查找最佳可点击节点(function(文案) {
        var 紧凑 = 文案.replace(/\\s+/g, '');
        return 紧凑 === '下一门' || 紧凑 === '下一课程' || 紧凑 === '继续评价'
          || 紧凑 === '继续评教' || 紧凑 === '返回列表' || 紧凑 === '返回评教列表'
          || 紧凑 === '返回考评列表';
      });
      var 返回点结果 = 尝试点击受限流菜单(
        'menu:返回列表',
        继续或返回按钮,
        '已点返回列表',
        '已点击继续/返回列表，准备检查下一项...'
      );
      if (返回点结果) {
        return 返回点结果;
      }

      // ⑧ 识别是否仍停留在登录页（去 #login 硬编码），并顺带反馈验证码与报错信息
      var 登帧 = 定位登录帧(文档列表);
      if (登帧) {
        var 验态 = 检测登录页验证码状态(登帧.窗口, 登帧.文档);
        var 登提示 = 提取登录页状态信息(登帧.文档);
        return JSON.stringify({
          状态: '在登录页',
          需要验证码: 验态.需要验证码,
          验证码类型: 验态.类型,
          报错文案: 登提示.报错文案,
          消息: 登提示.报错文案
            ? ('登录页提示：' + 登提示.报错文案)
            : '当前还在登录页，请先登录哦～'
        });
      }

      return JSON.stringify({
        状态: '等待加载',
        消息: '网页正在加载中，请稍等一下...'
      });
    })();
    """
            .replace("__SCENE__", 转义为Js字符串(规范场景))
            .replace("__LAST_SUBMITTED_FP__", 转义刚提交指纹)
            .replace("__BLOCKED_MENUS__", 屏蔽菜单字面量);
  }


  /**
   * 兼容 v1.0 调用签名：默认不开启“防全选一样”微调。
   */
  public static String 生成一键最优填充脚本(boolean 自动保存, String 默认评语) {
    return 生成一键最优填充脚本(自动保存, 默认评语, false);
  }


  /**
   * 生成一键最优填充脚本：
   * 满额填充评分框、最优评价下拉与单选（含矩阵表头列回查）、补空评语，严格避开筛选干扰控件；
   * 返回稳定单向脱敏表单指纹用于全自动状态机去重防死循环，可选开启“防全选一样”将同类型最后 1 题略降半档。
   */
  public static String 生成一键最优填充脚本(
      boolean 自动保存,
      String 默认评语,
      boolean 防全选一样
  ) {
    String 有效评语 = (默认评语 == null || 默认评语.trim().isEmpty())
        ? 默认老师好评语
        : 默认评语.trim();
    return "(function() {\n"
        + 构建通用辅助脚本()
        + """
      var 需要自动保存 = __AUTO_SAVE__;
      var 需要防全选一样 = __ANTI_ALL_SAME__;
      var 默认评语 = __DEFAULT_COMMENT__;
      var 文档列表 = 收集同源文档(window, 5);
      var 区间正则 = /(\\d+(?:\\.\\d+)?)\\s*[-~～至]\\s*(\\d+(?:\\.\\d+)?)/;
      var 干扰字段正则 = /(搜索|查询|检索|辅导员|姓名|学号|学年|学期|关键词|关键字|密码|验证码|账号|用户名)/;

      var 统计 = {
        填充数字框: 0,
        填充下拉框: 0,
        填充单选组: 0,
        填充评语: 0,
        防同档微调数: 0,
        微调说明: [],
        已触发保存: false,
        保存按钮文案: '',
        表单指纹: 计算表单脱敏指纹(文档列表),
        扫描帧数: 文档列表.length,
        详情: []
      };

      var 已填数字记录 = [];
      var 已填下拉记录 = [];
      var 已填单选记录 = [];


      function 格式化分值(数值) {
        if (Math.abs(数值 - Math.round(数值)) < 1e-6) {
          return String(Math.round(数值));
        }
        return String(Number(数值.toFixed(2)));
      }


      function 挑选次优候选项(候选列表, 已选索引或节点, 是节点比较) {
        if (!候选列表 || 候选列表.length < 2) {
          return null;
        }
        for (var 序号 = 0; 序号 < 候选列表.length; 序号++) {
          var 项 = 候选列表[序号];
          var 是同一项 = 是节点比较 ? (项.节点 === 已选索引或节点) : (项.索引 === 已选索引或节点);
          if (!是同一项) {
            return 项;
          }
        }
        return null;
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
          var 分值下限 = 0;
          var 分值上限 = 0;

          if (所在行) {
            var 行单元格 = 所在行.querySelectorAll('td, th');
            for (var 列号 = 0; 列号 < 行单元格.length; 列号++) {
              var 格文 = 规范空白(行单元格[列号].textContent || '');
              var 匹配 = 区间正则.exec(格文);
              if (匹配) {
                命中区间 = true;
                var 最小值 = parseFloat(匹配[1]);
                var 最大值 = parseFloat(匹配[2]);
                if (!isNaN(最大值) && 最大值 > 0) {
                  分值下限 = isNaN(最小值) ? 0 : 最小值;
                  分值上限 = 最大值;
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
              分值下限 = 0;
              分值上限 = (!isNaN(属性上限) && 属性上限 > 0) ? 属性上限 : 10;
              目标分值 = 格式化分值(分值上限);
            }
          }

          if (目标分值 !== null) {
            框.value = 目标分值;
            派发变更事件(框, 窗口);
            统计.填充数字框++;
            已填数字记录.push({ 框: 框, 窗口: 窗口, 下限: 分值下限, 上限: 分值上限 });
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
          var 选项文案表 = [];
          for (var 采号 = 0; 采号 < 选项表.length; 采号++) {
            选项文案表.push(规范空白(选项表[采号].textContent || 选项表[采号].label || ''));
          }
          var 下拉支持字母 = 判定同组支持字母等级(选项文案表);

          var 正向候选 = [];
          var 兜底中性 = [];
          for (var 选号 = 0; 选号 < 选项表.length; 选号++) {
            var 选项 = 选项表[选号];
            if (选项.disabled) {
              continue;
            }
            var 选项文 = 选项文案表[选号];
            var 得分 = 计算组内评价分(选项文, 下拉支持字母);
            if (得分 > 0) {
              正向候选.push({ 索引: 选号, 得分: 得分, 文案: 选项文 });
            } else if (判定是中性兜底词(选项文)) {
              兜底中性.push({ 索引: 选号, 得分: 1, 文案: 选项文 });
            }
          }

          if (正向候选.length > 0) {
            正向候选.sort(function(甲, 乙) {
              return 乙.得分 - 甲.得分;
            });
            var 最佳项 = 正向候选[0];
            下拉.selectedIndex = 最佳项.索引;
            if (选项表[最佳项.索引] && 'value' in 选项表[最佳项.索引]) {
              下拉.value = 选项表[最佳项.索引].value;
            }
            派发变更事件(下拉, 窗口);
            统计.填充下拉框++;
            已填下拉记录.push({
              下拉: 下拉,
              选项表: 选项表,
              窗口: 窗口,
              已选索引: 最佳项.索引,
              完整候选: 正向候选.concat(兜底中性)
            });
            统计.详情.push('下拉框[' + (下拉.name || 下拉.id || 统计.填充下拉框) + ']=' + 最佳项.文案);
          }
        }

        // ③ 评价单选组：按 name 分组，支持紧邻标签与矩阵表头列对齐兜底，绝不动筛选单选组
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
          var 组标签表 = [];
          for (var 标号 = 0; 标号 < 组内项.length; 标号++) {
            组标签表.push(提取单选标签文本(组内项[标号], 文档));
          }
          var 组支持字母 = 判定同组支持字母等级(组标签表);

          var 单选正向候选 = [];
          var 单选中性兜底 = [];
          for (var 项号 = 0; 项号 < 组内项.length; 项号++) {
            var 候选节点 = 组内项[项号];
            var 选项标签 = 组标签表[项号];
            var 分数 = 计算组内评价分(选项标签, 组支持字母);
            if (分数 > 0) {
              单选正向候选.push({ 节点: 候选节点, 得分: 分数, 文案: 选项标签 });
            } else if (判定是中性兜底词(选项标签)) {
              单选中性兜底.push({ 节点: 候选节点, 得分: 1, 文案: 选项标签 });
            }
          }

          if (单选正向候选.length > 0) {
            单选正向候选.sort(function(甲, 乙) {
              return 乙.得分 - 甲.得分;
            });
            var 最优单选 = 单选正向候选[0];
            最优单选.节点.checked = true;
            if (typeof 最优单选.节点.click === 'function') {
              最优单选.节点.click();
            }
            派发变更事件(最优单选.节点, 窗口);
            统计.填充单选组++;
            已填单选记录.push({
              组名: 组名,
              窗口: 窗口,
              已选节点: 最优单选.节点,
              完整候选: 单选正向候选.concat(单选中性兜底)
            });
            统计.详情.push('单选组[' + 组名 + ']=' + 最优单选.文案);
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

      // ⑤ 可选「防全选一样」拦截策略：同类型评分组 >= 2 时，把最后 1 题略降半档
      if (需要防全选一样) {
        if (已填单选记录.length >= 2) {
          var 末单选 = 已填单选记录[已填单选记录.length - 1];
          var 次优单选 = 挑选次优候选项(末单选.完整候选, 末单选.已选节点, true);
          if (次优单选 && 次优单选.节点) {
            次优单选.节点.checked = true;
            if (typeof 次优单选.节点.click === 'function') {
              次优单选.节点.click();
            }
            派发变更事件(次优单选.节点, 末单选.窗口);
            统计.防同档微调数++;
            统计.微调说明.push('最后1道单选改选「' + 次优单选.文案 + '」');
            统计.详情.push('防同档微调:单选[' + 末单选.组名 + ']=' + 次优单选.文案);
          }
        }

        if (已填下拉记录.length >= 2) {
          var 末下拉 = 已填下拉记录[已填下拉记录.length - 1];
          var 次优下拉 = 挑选次优候选项(末下拉.完整候选, 末下拉.已选索引, false);
          if (次优下拉) {
            末下拉.下拉.selectedIndex = 次优下拉.索引;
            if (末下拉.选项表[次优下拉.索引] && 'value' in 末下拉.选项表[次优下拉.索引]) {
              末下拉.下拉.value = 末下拉.选项表[次优下拉.索引].value;
            }
            派发变更事件(末下拉.下拉, 末下拉.窗口);
            统计.防同档微调数++;
            统计.微调说明.push('最后1个下拉改选「' + 次优下拉.文案 + '」');
            统计.详情.push('防同档微调:下拉=' + 次优下拉.文案);
          }
        }

        if (已填数字记录.length >= 2) {
          var 末数字 = 已填数字记录[已填数字记录.length - 1];
          if (末数字.上限 > 末数字.下限) {
            var 降步 = 末数字.上限 >= 5 ? 1 : (末数字.上限 > 1 ? 0.5 : 0.1);
            var 微调分 = Math.max(末数字.下限, 末数字.上限 - 降步);
            var 微调文 = 格式化分值(微调分);
            末数字.框.value = 微调文;
            派发变更事件(末数字.框, 末数字.窗口);
            统计.防同档微调数++;
            统计.微调说明.push('最后1个打分框微调为 ' + 微调文 + ' 分');
            统计.详情.push('防同档微调:数字框=' + 微调文);
          }
        }
      }

      var 总填充数 = 统计.填充数字框 + 统计.填充下拉框 + 统计.填充单选组 + 统计.填充评语;
      if (需要自动保存 && 总填充数 > 0) {
        var 保存目标 = 定位保存按钮(文档列表);
        if (保存目标 && 保存目标.按钮) {
          保存目标.按钮.click();
          统计.已触发保存 = true;
          统计.保存按钮文案 = 保存目标.文案;
          统计.详情.push('已触发保存:' + 保存目标.文案);
        }
      }

      return JSON.stringify(统计);
    })();
    """
            .replace("__AUTO_SAVE__", 自动保存 ? "true" : "false")
            .replace("__ANTI_ALL_SAME__", 防全选一样 ? "true" : "false")
            .replace("__DEFAULT_COMMENT__", 转义为Js字符串(有效评语));
  }


  /**
   * 单独触发当前考评/评教页的提交或保存按钮。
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
          消息: '已帮你点下【' + 保存目标.文案 + '】按钮啦'
        });
      }
      return JSON.stringify({
        已触发保存: false,
        按钮文案: '',
        消息: '当前页面没找到提交/保存按钮，可以直接在下方网页里手动点一下哦'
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
        诊断版本: '2.1',
        帧总数: 帧摘要.length,
        帧详情: 帧摘要
      }, null, 2);
    })();
    """;
  }
}
