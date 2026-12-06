import assert from 'node:assert/strict';
import { execFileSync } from 'node:child_process';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import vm from 'node:vm';

const 项目根目录 = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const 内核源文件 = path.join(
  项目根目录,
  'app/src/main/java/com/tiannvmu/hachimieval/考评脚本内核.java'
);


/**
 * 编译并调用真实 Java 类导出待测脚本，确保测试对象与最终打进 APK 的内核完全一致。
 */
function 导出全部待测脚本() {
  const 临时目录 = fs.mkdtempSync(path.join(os.tmpdir(), 'hachimi-kernel-test-'));
  const 导出器源文件 = path.join(临时目录, '导出脚本测试器.java');
  const 导出器源码 = `
import com.tiannvmu.hachimieval.考评脚本内核;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public class 导出脚本测试器 {
  public static void main(String[] args) throws Exception {
    Path 输出目录 = Path.of(args[0]);
    Files.writeString(
      输出目录.resolve("登录.js"),
      考评脚本内核.生成自动登录脚本("202600001", "TestPass123"),
      StandardCharsets.UTF_8
    );
    Files.writeString(
      输出目录.resolve("导航_辅导员.js"),
      考评脚本内核.生成导航到考评页脚本(),
      StandardCharsets.UTF_8
    );
    Files.writeString(
      输出目录.resolve("导航_老师评教.js"),
      考评脚本内核.生成导航脚本(考评脚本内核.场景_老师评教),
      StandardCharsets.UTF_8
    );
    Files.writeString(
      输出目录.resolve("填充_不保存.js"),
      考评脚本内核.生成一键最优填充脚本(false, "老师认真负责，感谢关心！"),
      StandardCharsets.UTF_8
    );
    Files.writeString(
      输出目录.resolve("填充_自动保存.js"),
      考评脚本内核.生成一键最优填充脚本(true, "老师认真负责，感谢关心！"),
      StandardCharsets.UTF_8
    );
    Files.writeString(
      输出目录.resolve("填充_防同档.js"),
      考评脚本内核.生成一键最优填充脚本(false, "老师备课认真、讲解清晰，收获很大！", true),
      StandardCharsets.UTF_8
    );
    Files.writeString(
      输出目录.resolve("点击保存.js"),
      考评脚本内核.生成点击保存脚本(),
      StandardCharsets.UTF_8
    );
    Files.writeString(
      输出目录.resolve("匿名诊断.js"),
      考评脚本内核.生成匿名诊断脚本(),
      StandardCharsets.UTF_8
    );
    Files.writeString(
      输出目录.resolve("登录_特殊字符.js"),
      考评脚本内核.生成自动登录脚本("202600001", args[1]),
      StandardCharsets.UTF_8
    );
  }
}
`;

  const jdk根目录 = process.env.JAVA_HOME || '';
  const javac命令 = (jdk根目录 && fs.existsSync(path.join(jdk根目录, 'bin/javac')))
    ? path.join(jdk根目录, 'bin/javac')
    : 'javac';
  const java命令 = (jdk根目录 && fs.existsSync(path.join(jdk根目录, 'bin/java')))
    ? path.join(jdk根目录, 'bin/java')
    : 'java';

  try {
    fs.writeFileSync(导出器源文件, 导出器源码, 'utf8');
    execFileSync(
      javac命令,
      ['-encoding', 'UTF-8', '-d', 临时目录, 内核源文件, 导出器源文件],
      { stdio: 'pipe' }
    );
    execFileSync(
      java命令,
      ['-Dfile.encoding=UTF-8', '-cp', 临时目录, '导出脚本测试器', 临时目录, 'P@ss\'\\"</script>99'],
      { stdio: 'pipe' }
    );

    const 读取 = (文件名) => fs.readFileSync(path.join(临时目录, 文件名), 'utf8');
    return {
      登录脚本: 读取('登录.js'),
      导航脚本: 读取('导航_辅导员.js'),
      导航评教脚本: 读取('导航_老师评教.js'),
      填充不保存脚本: 读取('填充_不保存.js'),
      填充自动保存脚本: 读取('填充_自动保存.js'),
      填充防同档脚本: 读取('填充_防同档.js'),
      点击保存脚本: 读取('点击保存.js'),
      匿名诊断脚本: 读取('匿名诊断.js'),
      登录特殊字符脚本: 读取('登录_特殊字符.js'),
    };
  } finally {
    fs.rmSync(临时目录, { recursive: true, force: true });
  }
}


class 模拟事件 {
  constructor(类型, 配置 = {}) {
    this.type = 类型;
    this.bubbles = !!配置.bubbles;
  }
}


class 模拟文本节点 {
  constructor(文本) {
    this.nodeType = 3;
    this.nodeValue = String(文本);
    this.parentElement = null;
  }

  get nextSibling() {
    if (!this.parentElement) {
      return null;
    }
    const 表 = this.parentElement.childNodes;
    const 位置 = 表.indexOf(this);
    return 位置 >= 0 && 位置 + 1 < 表.length ? 表[位置 + 1] : null;
  }
}


class 模拟元素 {
  constructor(标签名, 属性 = {}, 所属文档 = null) {
    this.nodeType = 1;
    this.tagName = 标签名.toUpperCase();
    this.ownerDocument = 所属文档;
    this.id = 属性.id || '';
    this.name = 属性.name || '';
    this.type = 属性.type !== undefined ? 属性.type : '';
    this.value = 属性.value !== undefined ? String(属性.value) : '';
    this.placeholder = 属性.placeholder || '';
    this.title = 属性.title || '';
    this.checked = !!属性.checked;
    this.disabled = !!属性.disabled;
    this.readOnly = !!属性.readOnly;
    this.hidden = !!属性.hidden;
    this.colSpan = 属性.colspan !== undefined ? Number(属性.colspan) : 1;
    this.rowSpan = 属性.rowspan !== undefined ? Number(属性.rowspan) : 1;
    this.style = Object.assign({ display: '', visibility: '', opacity: '1', position: '' }, 属性.style);
    this.attributes = Object.assign({}, 属性.attributes);
    if (属性.colspan !== undefined) {
      this.attributes.colspan = String(属性.colspan);
    }
    if (属性.rowspan !== undefined) {
      this.attributes.rowspan = String(属性.rowspan);
    }
    if (属性.for) {
      this.attributes.for = 属性.for;
      this.htmlFor = 属性.for;
    }
    if (属性.onclick) {
      this.attributes.onclick = '1';
      this._点击回调 = 属性.onclick;
    }
    if (属性.max !== undefined) {
      this.attributes.max = String(属性.max);
    }
    this.parentElement = null;
    this.childNodes = [];
    this.已派发事件 = [];
    this.点击次数 = 0;
    this.selectedIndex = 属性.selectedIndex !== undefined ? 属性.selectedIndex : 0;

    if (属性.text !== undefined) {
      this.追加子项(new 模拟文本节点(属性.text));
    }
  }

  get children() {
    return this.childNodes.filter((节点) => 节点.nodeType === 1);
  }

  get options() {
    if (this.tagName !== 'SELECT') {
      return undefined;
    }
    return this.children.filter((子项) => 子项.tagName === 'OPTION');
  }

  get nextSibling() {
    if (!this.parentElement) {
      return null;
    }
    const 表 = this.parentElement.childNodes;
    const 位置 = 表.indexOf(this);
    return 位置 >= 0 && 位置 + 1 < 表.length ? 表[位置 + 1] : null;
  }

  get offsetParent() {
    let 游标 = this;
    while (游标) {
      if (游标.hidden || (游标.style && 游标.style.display === 'none')) {
        return null;
      }
      游标 = 游标.parentElement;
    }
    return { tagName: 'BODY' };
  }

  get textContent() {
    return this.childNodes
      .map((节点) => (节点.nodeType === 3 ? 节点.nodeValue : 节点.textContent))
      .join('');
  }

  getAttribute(键名) {
    if (键名 in this.attributes) {
      return this.attributes[键名];
    }
    if (键名 === 'id') return this.id || null;
    if (键名 === 'name') return this.name || null;
    if (键名 === 'type') return this.type || null;
    return null;
  }

  追加子项(...节点表) {
    for (const 节点 of 节点表) {
      if (typeof 节点 === 'string') {
        const 文本 = new 模拟文本节点(节点);
        文本.parentElement = this;
        this.childNodes.push(文本);
      } else if (节点) {
        节点.parentElement = this;
        if (节点.nodeType === 1 && !节点.ownerDocument) {
          节点.ownerDocument = this.ownerDocument;
        }
        this.childNodes.push(节点);
      }
    }
    return this;
  }

  dispatchEvent(事件) {
    this.已派发事件.push(事件.type);
    return true;
  }

  click() {
    this.点击次数++;
    if (this.tagName === 'INPUT' && this.type === 'radio' && this.name && this.ownerDocument) {
      const 同组 = this.ownerDocument.querySelectorAll('input[type="radio"]');
      for (const 项 of 同组) {
        if (项.name === this.name) {
          项.checked = 项 === this;
        }
      }
    }
    // 贴近真实浏览器 DOM 点击事件冒泡行为
    let 游标 = this;
    while (游标) {
      if (typeof 游标._点击回调 === 'function') {
        游标._点击回调(this);
      }
      游标 = 游标.parentElement;
    }
  }

  querySelectorAll(选择器字符串) {
    const 片段表 = 选择器字符串.split(',').map((项) => 项.trim()).filter(Boolean);
    const 命中 = [];
    const 遍历 = (当前节点) => {
      for (const 子项 of 当前节点.children) {
        if (片段表.some((单项) => 匹配简单选择器(子项, 单项))) {
          命中.push(子项);
        }
        遍历(子项);
      }
    };
    遍历(this);
    return 命中;
  }

  querySelector(选择器字符串) {
    return this.querySelectorAll(选择器字符串)[0] || null;
  }
}


function 匹配简单选择器(元素, 选择器) {
  if (选择器.startsWith('#')) {
    return 元素.id === 选择器.slice(1);
  }
  if (选择器 === '[onclick]') {
    return 'onclick' in 元素.attributes;
  }
  const 属性正则 = /^([a-zA-Z0-9*]*)\[([a-zA-Z0-9_-]+)(?:="([^"]*)")?\]$/;
  const 匹配 = 属性正则.exec(选择器);
  if (匹配) {
    const 标签约束 = 匹配[1];
    const 属性名 = 匹配[2];
    const 属性值 = 匹配[3];
    if (标签约束 && 标签约束 !== '*' && 元素.tagName !== 标签约束.toUpperCase()) {
      return false;
    }
    if (属性名 === 'type') {
      return String(元素.type || '').toLowerCase() === String(属性值 || '').toLowerCase();
    }
    if (属性值 === undefined) {
      return 属性名 in 元素.attributes;
    }
    return String(元素.getAttribute(属性名) || '') === 属性值;
  }
  return 元素.tagName === 选择器.toUpperCase();
}


function 创建模拟窗口(配置 = {}) {
  const 文档 = {
    title: 配置.title || '',
    body: null,
    querySelectorAll(选择器) {
      return this.body.querySelectorAll(选择器);
    },
    querySelector(选择器) {
      return this.body.querySelector(选择器);
    },
  };
  文档.body = new 模拟元素('body', {}, 文档);

  const 窗口 = {
    document: 文档,
    Event: 模拟事件,
    frames: [],
    location: {
      pathname: 配置.pathname || '/',
      search: 配置.search || '',
      href: 'http://123.184.7.2:6063' + (配置.pathname || '/') + (配置.search || ''),
    },
    getComputedStyle(节点) {
      return 节点.style || {};
    },
  };
  return {
    窗口,
    文档,
    造(标签, 属性 = {}, 子项 = []) {
      const 节点 = new 模拟元素(标签, 属性, 文档);
      节点.追加子项(...子项);
      return 节点;
    },
  };
}


function 在沙箱中执行(脚本源码, 顶层窗口) {
  const 上下文 = vm.createContext({
    window: 顶层窗口,
    document: 顶层窗口.document,
    Event: 模拟事件,
    JSON,
    Math,
    String,
    Number,
    parseFloat,
    parseInt,
    isNaN,
    RegExp,
    Array,
    Object,
  });
  const 原始返回 = vm.runInContext(脚本源码, 上下文);
  return JSON.parse(原始返回);
}


function 运行全部测试() {
  const 脚本 = 导出全部待测脚本();
  const 通过清单 = [];

  // 场景 1：正常免验证码青果登录页（假占位框 + checkrand）
  {
    const { 窗口, 文档, 造 } = 创建模拟窗口({ title: '学工系统登录', pathname: '/login.aspx' });
    窗口.isxzyzm = false;
    let 提交调用次数 = 0;
    窗口.checkrand = () => {
      提交调用次数++;
    };

    const 假学号 = 造('input', { id: 'username1', type: 'text', value: '请输入学号' });
    const 真学号 = 造('input', { id: 'username', type: 'text', style: { display: 'none' } });
    const 假密码 = 造('input', { id: 'password1', type: 'text', value: '请输入密码' });
    const 真密码 = 造('input', { id: 'password', type: 'password', style: { display: 'none' } });
    const 验图 = 造('img', { id: 'randpic1', style: { display: 'none' } });
    const 验框 = 造('input', { id: 'randnumber', type: 'text', style: { display: 'none' } });
    const 登录按钮 = 造('input', { id: 'login', type: 'button', value: '登录' });
    文档.body.追加子项(假学号, 真学号, 假密码, 真密码, 验图, 验框, 登录按钮);

    const 结果 = 在沙箱中执行(脚本.登录脚本, 窗口);
    assert.equal(结果.状态, '已提交');
    assert.equal(假学号.style.display, 'none');
    assert.equal(假密码.style.display, 'none');
    assert.notEqual(真学号.style.display, 'none');
    assert.notEqual(真密码.style.display, 'none');
    assert.equal(真学号.value, '202600001');
    assert.equal(真密码.value, 'TestPass123');
    assert.ok(真学号.已派发事件.includes('input') && 真学号.已派发事件.includes('change'));
    assert.equal(提交调用次数, 1);
    通过清单.push('场景1：免验证码青果登录页假框切换、赋值与提交');
  }

  // 场景 2：验证码出现时严格中止提交（覆盖标志位与可见验证码图片两种情况）
  {
    for (const 模式 of ['标志开启', '图片可见']) {
      const { 窗口, 文档, 造 } = 创建模拟窗口({ title: '学工系统登录', pathname: '/login.aspx' });
      窗口.isxzyzm = 模式 === '标志开启';
      let 提交调用次数 = 0;
      窗口.checkrand = () => {
        提交调用次数++;
      };

      const 真学号 = 造('input', { id: 'username', type: 'text' });
      const 真密码 = 造('input', { id: 'password', type: 'password' });
      const 验图 = 造('img', {
        id: 'randpic1',
        style: { display: 模式 === '图片可见' ? 'inline-block' : 'none' },
      });
      const 验框 = 造('input', { id: 'randnumber', type: 'text', style: { display: 'none' } });
      const 登录按钮 = 造('input', { id: 'login', type: 'button', value: '登录' });
      文档.body.追加子项(真学号, 真密码, 验图, 验框, 登录按钮);

      const 结果 = 在沙箱中执行(脚本.登录脚本, 窗口);
      assert.equal(结果.状态, '需要验证码');
      assert.equal(提交调用次数, 0, '检测到验证码时绝不能调用 checkrand');
      assert.equal(登录按钮.点击次数, 0, '检测到验证码时绝不能点击登录按钮');
    }
    通过清单.push('场景2：验证码门禁（isxzyzm / #randpic1 可见）强制中止提交');
  }

  // 场景 3 & 4：拟真嵌套 iframe「考评辅导员」页（抗干扰 + 不自动保存 + 自动保存）
  {
    const 构建考评场景 = () => {
      const 顶层 = 创建模拟窗口({ title: '青果学工系统', pathname: '/MAINFRM.aspx' });
      const 子帧 = 创建模拟窗口({ title: '考评辅导员', pathname: '/xg/eval_fdy.aspx' });

      const 学年下拉 = 子帧.造('select', { id: 'selXnxq', name: 'xnxq', value: '2026-1' }, [
        子帧.造('option', { value: '2026-1', text: '2026-2027学年第一学期' }),
        子帧.造('option', { value: '2025-2', text: '2025-2026学年第二学期' }),
      ]);
      const 辅导员搜索框 = 子帧.造('input', {
        id: 'txtFdy',
        name: 'fdyName',
        type: 'text',
        value: '示例辅导员',
      });
      const 筛选单选_全部 = 子帧.造('input', { type: 'radio', name: 'filterStatus', value: 'all' });
      const 筛选单选_未评 = 子帧.造('input', {
        type: 'radio',
        name: 'filterStatus',
        value: 'todo',
        checked: true,
      });
      const 查询按钮 = 子帧.造('input', { type: 'button', value: '检索' });
      const 清空按钮 = 子帧.造('input', { type: 'button', value: '清空' });
      const 保存按钮 = 子帧.造('input', { type: 'button', name: 'btnSave', value: '保存' });

      const 顶部工具栏 = 子帧.造('div', {}, [
        学年下拉,
        子帧.造('span', { text: '辅导员' }),
        辅导员搜索框,
        子帧.造('label', {}, [筛选单选_全部, '全部']),
        子帧.造('label', {}, [筛选单选_未评, '未考评']),
        查询按钮,
        清空按钮,
        保存按钮,
      ]);

      const 评分表 = 子帧.造('table');
      评分表.追加子项(
        子帧.造('tr', {}, [
          子帧.造('th', { text: '考评指标' }),
          子帧.造('th', { text: '分值范围' }),
          子帧.造('th', { text: '得分' }),
        ])
      );

      const 分值框表 = [];
      for (let 编号 = 1; 编号 <= 10; 编号++) {
        const 框 = 子帧.造('input', {
          id: `score_${编号}`,
          name: `fs_${编号}`,
          type: 'text',
          value: '',
        });
        分值框表.push(框);
        评分表.追加子项(
          子帧.造('tr', {}, [
            子帧.造('td', { text: `思想引领与日常关怀指标 ${编号}` }),
            子帧.造('td', { text: '0.00-10.00' }),
            子帧.造('td', {}, [框]),
          ])
        );
      }

      const 小数分值框 = 子帧.造('input', { id: 'score_decimal', name: 'fs_dec', type: 'text' });
      评分表.追加子项(
        子帧.造('tr', {}, [
          子帧.造('td', { text: '附加表现分' }),
          子帧.造('td', { text: '0.00-12.50' }),
          子帧.造('td', {}, [小数分值框]),
        ])
      );

      const 综合等级下拉 = 子帧.造('select', { id: 'selLevel', name: 'zhpj', value: '' }, [
        子帧.造('option', { value: '', text: '请选择' }),
        子帧.造('option', { value: '1', text: '优秀' }),
        子帧.造('option', { value: '2', text: '良好' }),
        子帧.造('option', { value: '3', text: '合格' }),
        子帧.造('option', { value: '4', text: '不合格' }),
      ]);
      const 零区间文字框 = 子帧.造('input', { id: 'zeroRangeHint', type: 'text', value: '' });
      评分表.追加子项(
        子帧.造('tr', {}, [
          子帧.造('td', { text: '综合评价等级' }),
          子帧.造('td', { text: '0.00-0.00' }),
          子帧.造('td', {}, [综合等级下拉, 零区间文字框]),
        ])
      );

      子帧.文档.body.追加子项(顶部工具栏, 评分表);

      const 同源帧元素 = 顶层.造('iframe', { id: 'frmMain' });
      同源帧元素.contentWindow = 子帧.窗口;
      const 跨域帧元素 = 顶层.造('iframe', { id: 'frmCrossOrigin' });
      Object.defineProperty(跨域帧元素, 'contentWindow', {
        get() {
          throw new Error('Blocked a frame with origin from accessing a cross-origin frame');
        },
      });
      顶层.文档.body.追加子项(同源帧元素, 跨域帧元素);

      return {
        顶层,
        学年下拉,
        辅导员搜索框,
        筛选单选_全部,
        筛选单选_未评,
        查询按钮,
        清空按钮,
        保存按钮,
        分值框表,
        小数分值框,
        综合等级下拉,
        零区间文字框,
      };
    };

    // 场景 3：自动保存 = false
    const 场3 = 构建考评场景();
    const 结果3 = 在沙箱中执行(脚本.填充不保存脚本, 场3.顶层.窗口);
    assert.equal(结果3.扫描帧数, 2);
    assert.equal(结果3.填充数字框, 11);
    assert.equal(结果3.填充下拉框, 1);
    assert.equal(结果3.填充单选组, 0);
    assert.equal(结果3.已触发保存, false);

    for (const 框 of 场3.分值框表) {
      assert.equal(框.value, '10');
      assert.ok(框.已派发事件.includes('input') && 框.已派发事件.includes('change'));
    }
    assert.equal(场3.小数分值框.value, '12.5');
    assert.equal(场3.零区间文字框.value, '', '0.00-0.00 行输入框绝不应误填数字');
    assert.equal(场3.综合等级下拉.value, '1');
    assert.equal(场3.综合等级下拉.selectedIndex, 1);

    assert.equal(场3.学年下拉.value, '2026-1');
    assert.equal(场3.学年下拉.selectedIndex, 0);
    assert.equal(场3.辅导员搜索框.value, '示例辅导员');
    assert.equal(场3.筛选单选_未评.checked, true);
    assert.equal(场3.筛选单选_全部.checked, false);
    assert.equal(场3.保存按钮.点击次数, 0);
    assert.equal(场3.查询按钮.点击次数, 0);
    assert.equal(场3.清空按钮.点击次数, 0);
    通过清单.push('场景3：嵌套iframe辅导员考评满额填分、选优秀且顶部干扰项零误改、不自动保存');

    // 场景 4：自动保存 = true + 独立点保存脚本
    const 场4 = 构建考评场景();
    const 结果4 = 在沙箱中执行(脚本.填充自动保存脚本, 场4.顶层.窗口);
    assert.equal(结果4.已触发保存, true);
    assert.equal(场4.保存按钮.点击次数, 1);
    assert.equal(场4.清空按钮.点击次数, 0);
    assert.equal(场4.查询按钮.点击次数, 0);

    const 单独保存结果 = 在沙箱中执行(脚本.点击保存脚本, 场4.顶层.窗口);
    assert.equal(单独保存结果.已触发保存, true);
    assert.equal(场4.保存按钮.点击次数, 2);
    通过清单.push('场景4：自动保存开关与独立保存按钮精准命中且避开清空/检索');
  }

  // 场景 5：传统教务单选评教页 + 评语框（含否定词“不满意/不称职”防误选）
  {
    const { 窗口, 文档, 造 } = 创建模拟窗口({ title: '教学质量评价', pathname: '/jw/pj.aspx' });

    const 组1_差 = 造('input', { type: 'radio', name: 'radioItem_1', value: '4' });
    const 组1_优 = 造('input', { type: 'radio', name: 'radioItem_1', value: '1' });
    const 组2_不满 = 造('input', { type: 'radio', name: 'radioSatisfaction', value: '3' });
    const 组2_满意 = 造('input', { type: 'radio', name: 'radioSatisfaction', value: '2' });
    const 组2_超满意 = 造('input', { type: 'radio', name: 'radioSatisfaction', value: '1' });
    const 组3_不称职 = 造('input', { type: 'radio', name: 'radioDuty', value: '3' });
    const 组3_很称职 = 造('input', { type: 'radio', name: 'radioDuty', value: '1' });
    const 空评语框 = 造('textarea', { name: 'comment', value: '' });
    const 已有评语框 = 造('textarea', { name: 'manualComment', value: '手动写过的评语' });

    文档.body.追加子项(
      造('div', {}, [组1_差, '较差', 组1_优, '优秀']),
      造('div', {}, [组2_不满, '不满意', 组2_满意, '满意', 组2_超满意, '非常满意']),
      造('div', {}, [组3_不称职, '不称职', 组3_很称职, '非常称职']),
      空评语框,
      已有评语框
    );

    const 结果 = 在沙箱中执行(脚本.填充不保存脚本, 窗口);
    assert.equal(结果.填充单选组, 3);
    assert.equal(结果.填充评语, 1);
    assert.equal(组1_优.checked, true);
    assert.equal(组2_超满意.checked, true);
    assert.equal(组2_不满.checked, false);
    assert.equal(组3_很称职.checked, true);
    assert.equal(组3_不称职.checked, false);
    assert.equal(空评语框.value, '老师认真负责，感谢关心！');
    assert.equal(已有评语框.value, '手动写过的评语', '已手写评语绝不被覆盖');
    通过清单.push('场景5：传统教务单选组最优匹配、防否定词误判及只补空评语');
  }

  // 场景 6：匿名诊断严格零隐私泄露
  {
    const { 窗口, 文档, 造 } = 创建模拟窗口({
      title: '学工考评 202600001',
      pathname: '/xg/eval.aspx',
      search: '?stu=202600001&token=secret999',
    });
    文档.body.追加子项(
      造('table', {}, [
        造('tr', {}, [造('th', { text: '分值范围' }), 造('th', { text: '得分' })]),
      ]),
      造('input', { id: 'username', name: 'username', type: 'text', value: '202600001' }),
      造('input', { id: 'password', name: 'password', type: 'password', value: 'TestPass123' }),
      造('input', { id: 'teacher', name: 'teacher', type: 'text', value: '示例辅导员' }),
      造('input', { type: 'button', value: '保存' })
    );

    const 结果 = 在沙箱中执行(脚本.匿名诊断脚本, 窗口);
    const 序列化文本 = JSON.stringify(结果);
    assert.equal(结果.帧总数, 1);
    assert.ok(结果.帧详情[0].表头列表.includes('分值范围'));
    assert.ok(结果.帧详情[0].控件骨架.length >= 3);
    assert.equal(序列化文本.includes('202600001'), false, '诊断输出泄露学号');
    assert.equal(序列化文本.includes('TestPass123'), false, '诊断输出泄露密码');
    assert.equal(序列化文本.includes('示例辅导员'), false, '诊断输出泄露教师姓名');
    assert.equal(序列化文本.includes('secret999'), false, '诊断输出泄露 URL 查询参数');
    通过清单.push('场景6：匿名诊断骨架输出完整且零隐私/零敏感值泄露');
  }

  // 场景 7：辅导员模式导航脚本三级状态跃迁（点主控 → 点辅导员考评 → 识别已在考评页）
  {
    const { 窗口, 文档, 造 } = 创建模拟窗口({ title: '系统主页', pathname: '/MAINFRM.aspx' });
    const 卡片容器 = 造('div', { style: { display: 'none' } });
    const 考评表单容器 = 造('div', { style: { display: 'none' } });

    const 主控按钮 = 造('a', {
      text: '主控',
      onclick: () => {
        卡片容器.style.display = 'block';
      },
    });
    const 考评卡片 = 造('div', {
      text: '辅导员考评',
      onclick: () => {
        考评表单容器.style.display = 'block';
      },
    });
    卡片容器.追加子项(考评卡片);

    考评表单容器.追加子项(
      造('table', {}, [
        造('tr', {}, [造('th', { text: '分值范围' })]),
        造('tr', {}, [
          造('td', { text: '0.00-10.00' }),
          造('td', {}, [造('input', { type: 'text', name: 's1' })]),
        ]),
      ])
    );
    文档.body.追加子项(主控按钮, 卡片容器, 考评表单容器);

    const 第一步 = 在沙箱中执行(脚本.导航脚本, 窗口);
    assert.equal(第一步.状态, '已点主控');
    const 第二步 = 在沙箱中执行(脚本.导航脚本, 窗口);
    assert.equal(第二步.状态, '已点辅导员考评');
    const 第三步 = 在沙箱中执行(脚本.导航脚本, 窗口);
    assert.equal(第三步.状态, '已在考评页');
    通过清单.push('场景7：辅导员导航脚本三跳跃迁（主控 → 辅导员考评 → 识别考评页）');
  }

  // 场景 8：特殊字符密码安全转义 & 非评价含“优”下拉防误伤
  {
    const { 窗口, 文档, 造 } = 创建模拟窗口({ title: '登录边界', pathname: '/login.aspx' });
    窗口.isxzyzm = false;
    let 提交数 = 0;
    窗口.checkrand = () => {
      提交数++;
    };
    const 真学号 = 造('input', { id: 'username', type: 'text' });
    const 真密码 = 造('input', { id: 'password', type: 'password' });
    const 隐藏验图 = 造('img', { id: 'randpic1', style: { display: 'none' } });
    const 排序下拉 = 造('select', { name: 'sortBy', value: 'default' }, [
      造('option', { value: 'default', text: '默认顺序' }),
      造('option', { value: 'prio', text: '按优先级排序' }),
      造('option', { value: 'opt', text: '系统优化模式' }),
    ]);
    文档.body.追加子项(真学号, 真密码, 隐藏验图, 排序下拉);

    const 登结果 = 在沙箱中执行(脚本.登录特殊字符脚本, 窗口);
    assert.equal(登结果.状态, '已提交');
    assert.equal(真密码.value, 'P@ss\'\\"</script>99');
    assert.equal(提交数, 1);

    const 填结果 = 在沙箱中执行(脚本.填充不保存脚本, 窗口);
    assert.equal(填结果.填充下拉框, 0, '含“优先/优化”的非评价下拉绝不能被单字“优”误改');
    assert.equal(排序下拉.value, 'default');
    通过清单.push('场景8：特殊字符密码安全转义与“优先/优化”下拉防误伤');
  }

  // 场景 9（v2.0 新增）：教学评价双步导航（主控 → 教学评价磁贴含副标题）
  {
    const { 窗口, 文档, 造 } = 创建模拟窗口({ title: '教学综合管理服务平台', pathname: '/MAINFRM.aspx' });
    const 主控磁贴面板 = 造('div', { style: { display: 'none' } });
    let 教学评价点击次数 = 0;

    const 主控入口 = 造('a', {
      text: '主控',
      onclick: () => {
        主控磁贴面板.style.display = 'block';
      },
    });
    const 教学评价磁贴 = 造('div', {
      onclick: () => {
        教学评价点击次数++;
      },
    }, [
      造('h4', { text: '教学评价' }),
      造('p', { text: '线上问卷调查和教学评价表' }),
    ]);
    主控磁贴面板.追加子项(教学评价磁贴);
    文档.body.追加子项(主控入口, 主控磁贴面板);

    const 跳1 = 在沙箱中执行(脚本.导航评教脚本, 窗口);
    assert.equal(跳1.状态, '已点主控');
    assert.equal(主控磁贴面板.style.display, 'block');

    const 跳2 = 在沙箱中执行(脚本.导航评教脚本, 窗口);
    assert.equal(跳2.状态, '已点教学评价');
    assert.equal(教学评价点击次数, 1);
    通过清单.push('场景9：教学评价导航精准跃迁（主控 → 教学评价磁贴）');
  }

  // 场景 10（v2.0 新增）：待评课程列表跳过已评行、点第一门未评最右侧「评价」与清空态识别
  {
    const { 窗口, 文档, 造 } = 创建模拟窗口({ title: '学生教学评价', pathname: '/jw/jxpj_list.aspx' });
    let 菜单误点数 = 0;
    const 左侧菜单 = 造('a', {
      text: '教学评价',
      onclick: () => {
        菜单误点数++;
      },
    });
    const 筛选条 = 造('div', {}, [造('span', { text: '限未提交' })]);

    const 已评查看钮 = 造('a', { text: '查看' });
    const 课1左钮 = 造('a', { text: '详情' });
    const 课1评价钮 = 造('a', { text: '评价' });
    const 课2评价钮 = 造('a', { text: '评价' });

    const 列表表 = 造('table', {}, [
      造('thead', {}, [
        造('tr', {}, [
          造('th', { text: '序号' }),
          造('th', { text: '课程名称' }),
          造('th', { text: '任课教师' }),
          造('th', { text: '状态' }),
          造('th', { text: '操作' }),
        ]),
      ]),
      造('tbody', {}, [
        造('tr', {}, [
          造('td', { text: '1' }),
          造('td', { text: '线性代数' }),
          造('td', { text: '张老师' }),
          造('td', { text: '已提交' }),
          造('td', {}, [已评查看钮]),
        ]),
        造('tr', {}, [
          造('td', { text: '2' }),
          造('td', { text: '高等数学' }),
          造('td', { text: '李老师' }),
          造('td', { text: '未提交' }),
          造('td', {}, [课1左钮, 课1评价钮]),
        ]),
        造('tr', {}, [
          造('td', { text: '3' }),
          造('td', { text: '大学英语' }),
          造('td', { text: '王老师' }),
          造('td', { text: '未提交' }),
          造('td', {}, [课2评价钮]),
        ]),
      ]),
    ]);
    文档.body.追加子项(左侧菜单, 筛选条, 列表表);

    const 列表结果 = 在沙箱中执行(脚本.导航评教脚本, 窗口);
    assert.equal(列表结果.状态, '已点课程评价');
    assert.equal(列表结果.剩余门数, 2);
    assert.equal(列表结果.课程名, '高等数学');
    assert.equal(课1评价钮.点击次数, 1);
    assert.equal(课2评价钮.点击次数, 0);
    assert.equal(已评查看钮.点击次数, 0);
    assert.equal(菜单误点数, 0);

    // 模拟全部课程评完后的空列表状态：应返回「全部评完」且绝不误点左侧菜单
    课1评价钮.style.display = 'none';
    课2评价钮.style.display = 'none';
    const 清空结果 = 在沙箱中执行(脚本.导航评教脚本, 窗口);
    assert.equal(清空结果.状态, '全部评完');
    assert.equal(清空结果.剩余门数, 0);
    assert.equal(菜单误点数, 0, '全部评完时绝不可回头乱点教学评价菜单');
    通过清单.push('场景10：待评课程列表跳过已评行点击第一门未评「评价」及清空态识别');
  }

  // 场景 11（v2.0 新增）：矩阵量表光秃秃 radio 按表头 th 列对齐选最优（支持 colspan + rowspan）
  {
    const { 窗口, 文档, 造 } = 创建模拟窗口({ title: '课堂教学质量评价', pathname: '/jw/jxpj_form.aspx' });

    const 矩阵表 = 造('table', {}, [
      造('thead', {}, [
        造('tr', {}, [
          造('th', { text: '序号', rowspan: 2 }),
          造('th', { text: '评价指标', rowspan: 2 }),
          造('th', { text: '满意度档位', colspan: 4 }),
        ]),
        造('tr', {}, [
          造('th', { text: '非常满意' }),
          造('th', { text: '满意' }),
          造('th', { text: '一般' }),
          造('th', { text: '不满意' }),
        ]),
      ]),
    ]);

    const 行数组 = [];
    for (let 题号 = 1; 题号 <= 3; 题号++) {
      // 刻意将 value 设为纯数字编码且单元格内无任何文字，强校验列头回查
      const 选非常满意 = 造('input', { type: 'radio', name: `mq_${题号}`, value: '1' });
      const 选满意 = 造('input', { type: 'radio', name: `mq_${题号}`, value: '2' });
      const 选一般 = 造('input', { type: 'radio', name: `mq_${题号}`, value: '3' });
      const 选不满意 = 造('input', { type: 'radio', name: `mq_${题号}`, value: '4' });
      行数组.push({ 选非常满意, 选满意, 选一般, 选不满意 });
      矩阵表.追加子项(
        造('tr', {}, [
          造('td', { text: String(题号) }),
          造('td', { text: `教学质量指标 ${题号}` }),
          造('td', {}, [选非常满意]),
          造('td', {}, [选满意]),
          造('td', {}, [选一般]),
          造('td', {}, [选不满意]),
        ])
      );
    }
    文档.body.追加子项(矩阵表);

    // 同步检验导航脚本也能靠表头识别出已进入评教打分表
    const 导航态 = 在沙箱中执行(脚本.导航评教脚本, 窗口);
    assert.equal(导航态.状态, '已在评教页');

    const 填充态 = 在沙箱中执行(脚本.填充不保存脚本, 窗口);
    assert.equal(填充态.填充单选组, 3);
    for (const 行 of 行数组) {
      assert.equal(行.选非常满意.checked, true, '矩阵无字 radio 应按列头选中「非常满意」');
      assert.equal(行.选满意.checked, false);
      assert.equal(行.选不满意.checked, false);
    }
    通过清单.push('场景11：矩阵量表无文字 radio 跨 colspan/rowspan 表头列对齐选最优');
  }

  // 场景 12（v2.0 新增）：防“全选一样”拦截微调（最后 1 题略降半档：单选 + 下拉 + 数字框全覆盖）
  {
    const { 窗口, 文档, 造 } = 创建模拟窗口({ title: '防全选同档测试', pathname: '/jw/pj_anti.aspx' });

    // A. 3 道矩阵单选（表头带 colspan 合并）
    const 单选表 = 造('table', {}, [
      造('tr', {}, [
        造('th', { text: '题目说明', colspan: 2 }),
        造('th', { text: '非常赞同' }),
        造('th', { text: '赞同' }),
        造('th', { text: '不赞同' }),
      ]),
    ]);
    const 单选行 = [];
    for (let 号 = 1; 号 <= 3; 号++) {
      const 最高 = 造('input', { type: 'radio', name: `rq_${号}`, value: '5' });
      const 次优 = 造('input', { type: 'radio', name: `rq_${号}`, value: '4' });
      const 否定 = 造('input', { type: 'radio', name: `rq_${号}`, value: '1' });
      单选行.push({ 最高, 次优, 否定 });
      单选表.追加子项(
        造('tr', {}, [
          造('td', { text: String(号) }),
          造('td', { text: `课堂互动指标 ${号}` }),
          造('td', {}, [最高]),
          造('td', {}, [次优]),
          造('td', {}, [否定]),
        ])
      );
    }

    // B. 2 个评价下拉
    const 下拉1 = 造('select', { name: 'sel_1', value: '' }, [
      造('option', { value: '', text: '请选择' }),
      造('option', { value: 'A', text: '优秀' }),
      造('option', { value: 'B', text: '良好' }),
      造('option', { value: 'D', text: '不合格' }),
    ]);
    const 下拉2 = 造('select', { name: 'sel_2', value: '' }, [
      造('option', { value: '', text: '请选择' }),
      造('option', { value: 'A', text: '优秀' }),
      造('option', { value: 'B', text: '良好' }),
      造('option', { value: 'D', text: '不合格' }),
    ]);

    // C. 3 个分值数字框
    const 分框1 = 造('input', { type: 'text', name: 'n1' });
    const 分框2 = 造('input', { type: 'text', name: 'n2' });
    const 分框3 = 造('input', { type: 'text', name: 'n3' });
    const 分数表 = 造('table', {}, [
      造('tr', {}, [造('td', { text: '0.00-10.00' }), 造('td', {}, [分框1])]),
      造('tr', {}, [造('td', { text: '0.00-10.00' }), 造('td', {}, [分框2])]),
      造('tr', {}, [造('td', { text: '0.00-10.00' }), 造('td', {}, [分框3])]),
    ]);

    文档.body.追加子项(单选表, 下拉1, 下拉2, 分数表);

    const 结果 = 在沙箱中执行(脚本.填充防同档脚本, 窗口);
    assert.equal(结果.防同档微调数, 3);
    assert.equal(单选行[0].最高.checked, true);
    assert.equal(单选行[1].最高.checked, true);
    assert.equal(单选行[2].次优.checked, true, '最后 1 道单选应降半档选「赞同」');
    assert.equal(单选行[2].最高.checked, false);

    assert.equal(下拉1.value, 'A');
    assert.equal(下拉2.value, 'B', '最后 1 个评价下拉应降半档选「良好」');

    assert.equal(分框1.value, '10');
    assert.equal(分框2.value, '10');
    assert.equal(分框3.value, '9', '最后 1 个数字打分框应略降 1 分填 9');
    通过清单.push('场景12：防“全选一样”微调最后 1 题略降半档（单选/下拉/数字框全覆盖）');
  }

  // 场景 13（v2.0 新增）：教学评价提交按钮精准识别（提交评价/确定提交/保存并提交，避开暂存与返回）
  {
    for (const 按钮文案 of ['提交评价', '确定提交', '保存并提交']) {
      const { 窗口, 文档, 造 } = 创建模拟窗口({ title: '评教交卷测试', pathname: '/jw/pj_sub.aspx' });
      const 暂存钮 = 造('button', { text: '暂存' });
      const 返回钮 = 造('button', { text: '返回' });
      const 清空钮 = 造('input', { type: 'button', value: '清空' });
      const 交卷钮 = 造('button', { text: 按钮文案 });
      文档.body.追加子项(暂存钮, 返回钮, 清空钮, 交卷钮);

      const 结果 = 在沙箱中执行(脚本.点击保存脚本, 窗口);
      assert.equal(结果.已触发保存, true);
      assert.equal(结果.按钮文案, 按钮文案);
      assert.equal(交卷钮.点击次数, 1);
      assert.equal(暂存钮.点击次数, 0);
      assert.equal(返回钮.点击次数, 0);
      assert.equal(清空钮.点击次数, 0);
    }
    通过清单.push('场景13：教学评价交卷按钮精准识别（提交评价/确定提交/保存并提交）');
  }

  // 场景 14（v2.0 新增）：验证码输入框 #randnumber 可见门禁专项中止验证
  {
    const { 窗口, 文档, 造 } = 创建模拟窗口({ title: '教务新站登录', pathname: '/jw/login.aspx' });
    let 提交数 = 0;
    窗口.checkrand = () => {
      提交数++;
    };
    const 真学号 = 造('input', { id: 'username', type: 'text' });
    const 真密码 = 造('input', { id: 'password', type: 'password' });
    // 不设 isxzyzm 且无 #randpic1，但 #randnumber 输入框可见且启用
    const 验证码框 = 造('input', { id: 'randnumber', type: 'text' });
    const 登录钮 = 造('button', { id: 'login', text: '登录' });
    文档.body.追加子项(真学号, 真密码, 验证码框, 登录钮);

    const 结果 = 在沙箱中执行(脚本.登录脚本, 窗口);
    assert.equal(结果.状态, '需要验证码');
    assert.equal(提交数, 0, '检测到可见验证码框时绝不可调用 checkrand');
    assert.equal(登录钮.点击次数, 0, '检测到可见验证码框时绝不可点击登录按钮');
    通过清单.push('场景14：#randnumber 验证码框可见门禁强制中止提交');
  }

  console.log(`✅ 全部 ${通过清单.length}/${通过清单.length} 项考评脚本内核行为测试通过！`);
  for (const 条目 of 通过清单) {
    console.log(`  - ${条目}`);
  }
}

运行全部测试();
