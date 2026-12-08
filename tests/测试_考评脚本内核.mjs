import assert from 'node:assert/strict';
import { execFileSync } from 'node:child_process';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import vm from 'node:vm';

const 项目根目录 = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const 规则引擎源文件 = path.join(
  项目根目录,
  'app/src/main/java/com/tiannvmu/hachimieval/全自动规则引擎.java'
);
const 内核源文件 = path.join(
  项目根目录,
  'app/src/main/java/com/tiannvmu/hachimieval/考评脚本内核.java'
);


/**
 * 编译并调用真实 Java 类导出全部待测脚本与规则引擎真值结果，
 * 确保测试对象与最终打进 APK 的内核完全一致。
 */
function 编译并导出测试夹具() {
  const 临时目录 = fs.mkdtempSync(path.join(os.tmpdir(), 'hachimi-kernel-test-'));
  const 导出器源文件 = path.join(临时目录, '导出脚本测试器.java');
  const 导出器源码 = `
import com.tiannvmu.hachimieval.全自动规则引擎;
import com.tiannvmu.hachimieval.考评脚本内核;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Set;

public class 导出脚本测试器 {
  public static void main(String[] args) throws Exception {
    Path 输出目录 = Path.of(args[0]);
    Files.writeString(
      输出目录.resolve("登录.js"),
      考评脚本内核.生成自动登录脚本("202600001", "TestPass123"),
      StandardCharsets.UTF_8
    );
    Files.writeString(
      输出目录.resolve("登录结果检查.js"),
      考评脚本内核.生成登录结果检查脚本(),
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
      输出目录.resolve("导航_带屏蔽菜单.js"),
      考评脚本内核.生成导航脚本(
        考评脚本内核.场景_老师评教,
        "",
        Collections.singleton("menu:教学评价")
      ),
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

    // 1. 熔断器：同指纹尝试、单次自愈、成功去重、无进展熔断
    全自动规则引擎.全自动熔断器 熔断 = new 全自动规则引擎.全自动熔断器(3);
    boolean f1尝试1 = 熔断.允许尝试填表("form_1");
    boolean f1自愈1 = 熔断.申请全选一样自愈();
    boolean f1尝试2 = 熔断.允许尝试填表("form_1");
    boolean f1自愈2 = 熔断.申请全选一样自愈();
    boolean f1尝试3 = 熔断.允许尝试填表("form_1");
    boolean f1记功1 = 熔断.记录提交成功("form_1");
    boolean f1记功重复 = 熔断.记录提交成功("form_1");
    boolean f1已成 = 熔断.是否已成功提交过("form_1");
    boolean f2尝试1 = 熔断.允许尝试填表("form_2");
    boolean f2可自愈 = 熔断.当前可自愈();
    boolean f2记功 = 熔断.记录提交成功("form_2");
    int 已完成数 = 熔断.获取已完成门数();

    int 无进展触发步 = -1;
    for (int 步 = 1; 步 <= 12; 步++) {
      if (熔断.记录无进展并检查熔断()) {
        无进展触发步 = 步;
        break;
      }
    }

    // 2. 空列表连续稳定确认（P0-3）
    全自动规则引擎.全自动熔断器 空表验证 = new 全自动规则引擎.全自动熔断器();
    boolean 空未就绪 = 空表验证.记录空列表确认并判断是否稳定通关(false, false);
    boolean 空普1 = 空表验证.记录空列表确认并判断是否稳定通关(true, false);
    boolean 空普2 = 空表验证.记录空列表确认并判断是否稳定通关(true, false);
    boolean 空普3 = 空表验证.记录空列表确认并判断是否稳定通关(true, false);
    空表验证.重置空列表确认计数();
    boolean 空明1 = 空表验证.记录空列表确认并判断是否稳定通关(true, true);
    boolean 空明2 = 空表验证.记录空列表确认并判断是否稳定通关(true, true);

    // 3. 菜单冷却限流（P0-4）
    全自动规则引擎.全自动熔断器 菜单验证 = new 全自动规则引擎.全自动熔断器();
    String 菜单首次 = 菜单验证.评估菜单点击许可("menu:教学评价", 1000L).name();
    菜单验证.登记菜单已点击("menu:教学评价", 1000L);
    String 菜单2秒后 = 菜单验证.评估菜单点击许可("menu:教学评价", 3000L).name();
    Set<String> 冷却屏蔽集 = 菜单验证.获取本轮屏蔽菜单键集(3000L);
    boolean 屏蔽含评教 = 冷却屏蔽集.contains("menu:教学评价");
    String 菜单5秒后 = 菜单验证.评估菜单点击许可("menu:教学评价", 6000L).name();
    菜单验证.登记菜单已点击("menu:教学评价", 6000L);
    String 菜单第3次 = 菜单验证.评估菜单点击许可("menu:教学评价", 20000L).name();
    菜单验证.记录实质进展();
    String 菜单进展后 = 菜单验证.评估菜单点击许可("menu:教学评价", 21000L).name();

    // 4. 单飞任务协调器（P0-5 + 子窗销毁/看门狗强制解锁防永久死锁）
    全自动规则引擎.单飞任务协调器 协调 = new 全自动规则引擎.单飞任务协调器();
    long r1 = 协调.开启新运行();
    long s1 = 协调.尝试申请单飞令牌(r1);
    long 并发重入 = 协调.尝试申请单飞令牌(r1);
    boolean 错步校验 = 协调.校验并释放单飞令牌(r1, s1 + 99);
    boolean 正确释放 = 协调.校验并释放单飞令牌(r1, s1);
    long s2 = 协调.尝试申请单飞令牌(r1);
    协调.停止当前运行();
    boolean 停止后过期校验 = 协调.校验并释放单飞令牌(r1, s2);

    // 4-B. 强制释放当前在飞调用 & 看门狗指定步释放专项
    全自动规则引擎.单飞任务协调器 死锁测试器 = new 全自动规则引擎.单飞任务协调器();
    long dr = 死锁测试器.开启新运行();
    boolean 空闲强释 = 死锁测试器.强制释放当前在飞调用(dr);
    long ds1 = 死锁测试器.尝试申请单飞令牌(dr);
    boolean 错号强释 = 死锁测试器.强制释放当前在飞调用(dr + 1);
    boolean 在飞仍在 = 死锁测试器.是否调用进行中();
    boolean 子窗强释成功 = 死锁测试器.强制释放当前在飞调用(dr);
    boolean 姗姗来迟旧回调被拒 = !死锁测试器.校验并释放单飞令牌(dr, ds1);
    long ds2 = 死锁测试器.尝试申请单飞令牌(dr);
    boolean 错步看门狗拒释 = !死锁测试器.强制释放指定在飞步(dr, ds2 - 1);
    boolean 精准看门狗强释 = 死锁测试器.强制释放指定在飞步(dr, ds2);
    long ds3 = 死锁测试器.尝试申请单飞令牌(dr);

    // 5. 弹窗分类（含 P1-7 confirm cancel 铁律与防误杀）
    全自动规则引擎.弹窗判定结果 核对提交确认 = 全自动规则引擎.判定全自动弹窗策略(true, "请核对填写内容是否有误，确认提交吗？", true);
    全自动规则引擎.弹窗判定结果 全选一样确认 = 全自动规则引擎.判定全自动弹窗策略(true, "所有选项不能全部相同，是否仍要强行提交？", true);
    全自动规则引擎.弹窗判定结果 未填强交确认 = 全自动规则引擎.判定全自动弹窗策略(true, "存在未填写的必答题，是否强行提交？", true);
    全自动规则引擎.弹窗判定结果 请填完整提示 = 全自动规则引擎.判定全自动弹窗策略(false, "请填写完整后再提交", true);

    StringBuilder json = new StringBuilder();
    json.append("{");
    json.append("\\"迁移_旧6063_老师\\":\\"").append(全自动规则引擎.计算平滑迁移入口("http://123.184.7.2:6063/", "teacher")).append("\\",");
    json.append("\\"迁移_旧6063_辅导员\\":\\"").append(全自动规则引擎.计算平滑迁移入口("http://123.184.7.2:6063/", "counselor")).append("\\",");
    json.append("\\"迁移_旧6062_辅导员\\":\\"").append(全自动规则引擎.计算平滑迁移入口("http://123.184.7.2:6062/cas/login.action", "counselor")).append("\\",");
    json.append("\\"迁移_外校自定义_老师\\":\\"").append(全自动规则引擎.计算平滑迁移入口("https://jw.example.edu.cn/login", "teacher")).append("\\",");
    json.append("\\"迁移_外校自定义_辅导员\\":\\"").append(全自动规则引擎.计算平滑迁移入口("https://jw.example.edu.cn/login", "counselor")).append("\\",");
    json.append("\\"匹配_6062子路径\\":").append(全自动规则引擎.网址主机端口匹配("http://123.184.7.2:6062/cas/login.action", "http://123.184.7.2:6062/")).append(",");
    json.append("\\"匹配_6062对比6063\\":").append(全自动规则引擎.网址主机端口匹配("http://123.184.7.2:6063/MAINFRM.aspx", "http://123.184.7.2:6062/")).append(",");
    json.append("\\"短标识_6062\\":\\"").append(全自动规则引擎.提取端口短标识("http://123.184.7.2:6062/", "teacher")).append("\\",");
    json.append("\\"短标识_6063\\":\\"").append(全自动规则引擎.提取端口短标识("http://123.184.7.2:6063/", "counselor")).append("\\",");
    json.append("\\"弹窗_确认提交\\":\\"").append(全自动规则引擎.判定全自动弹窗策略(true, "确认提交评价吗？提交后不可修改", true).动作.name()).append("\\",");
    json.append("\\"弹窗_保存成功\\":\\"").append(全自动规则引擎.判定全自动弹窗策略(false, "保存成功！", true).动作.name()).append("\\",");
    json.append("\\"弹窗_评价成功\\":\\"").append(全自动规则引擎.判定全自动弹窗策略(false, "评价成功，感谢参与", true).动作.name()).append("\\",");
    json.append("\\"弹窗_全选一样_可自愈\\":\\"").append(全自动规则引擎.判定全自动弹窗策略(false, "所有指标不能全部选择相同选项！", true).动作.name()).append("\\",");
    json.append("\\"弹窗_全选一样_不可自愈\\":\\"").append(全自动规则引擎.判定全自动弹窗策略(false, "所有指标不能全部选择相同选项！", false).动作.name()).append("\\",");
    json.append("\\"弹窗_密码错\\":\\"").append(全自动规则引擎.判定全自动弹窗策略(false, "账号或密码有误!", true).动作.name()).append("\\",");
    json.append("\\"弹窗_未填必填\\":\\"").append(全自动规则引擎.判定全自动弹窗策略(false, "还有未填写的必答题，请完善", true).动作.name()).append("\\",");
    json.append("\\"弹窗_高危确认\\":\\"").append(全自动规则引擎.判定全自动弹窗策略(true, "确定清空所有记录并删除吗？", true).动作.name()).append("\\",");
    json.append("\\"弹窗_未知确认\\":\\"").append(全自动规则引擎.判定全自动弹窗策略(true, "是否切换实验班视图？", true).动作.name()).append("\\",");
    json.append("\\"弹窗_普通通知\\":\\"").append(全自动规则引擎.判定全自动弹窗策略(false, "请秉持客观公正原则评教", true).动作.name()).append("\\",");
    json.append("\\"核对提交确认_动作\\":\\"").append(核对提交确认.动作.name()).append("\\",");
    json.append("\\"核对提交确认_取消\\":").append(核对提交确认.确认框应取消).append(",");
    json.append("\\"全选一样确认_动作\\":\\"").append(全选一样确认.动作.name()).append("\\",");
    json.append("\\"全选一样确认_取消\\":").append(全选一样确认.确认框应取消).append(",");
    json.append("\\"未填强交确认_动作\\":\\"").append(未填强交确认.动作.name()).append("\\",");
    json.append("\\"未填强交确认_取消\\":").append(未填强交确认.确认框应取消).append(",");
    json.append("\\"请填完整提示_动作\\":\\"").append(请填完整提示.动作.name()).append("\\",");
    json.append("\\"请填完整提示_取消\\":").append(请填完整提示.确认框应取消).append(",");
    json.append("\\"熔断_f1尝试1\\":").append(f1尝试1).append(",");
    json.append("\\"熔断_f1自愈1\\":").append(f1自愈1).append(",");
    json.append("\\"熔断_f1尝试2\\":").append(f1尝试2).append(",");
    json.append("\\"熔断_f1自愈2\\":").append(f1自愈2).append(",");
    json.append("\\"熔断_f1尝试3\\":").append(f1尝试3).append(",");
    json.append("\\"熔断_f1记功1\\":").append(f1记功1).append(",");
    json.append("\\"熔断_f1记功重复\\":").append(f1记功重复).append(",");
    json.append("\\"熔断_f1已成\\":").append(f1已成).append(",");
    json.append("\\"熔断_f2尝试1\\":").append(f2尝试1).append(",");
    json.append("\\"熔断_f2可自愈\\":").append(f2可自愈).append(",");
    json.append("\\"熔断_f2记功\\":").append(f2记功).append(",");
    json.append("\\"熔断_已完成数\\":").append(已完成数).append(",");
    json.append("\\"熔断_无进展触发步\\":").append(无进展触发步).append(",");
    json.append("\\"空未就绪\\":").append(空未就绪).append(",");
    json.append("\\"空普1\\":").append(空普1).append(",");
    json.append("\\"空普2\\":").append(空普2).append(",");
    json.append("\\"空普3\\":").append(空普3).append(",");
    json.append("\\"空明1\\":").append(空明1).append(",");
    json.append("\\"空明2\\":").append(空明2).append(",");
    json.append("\\"菜单首次\\":\\"").append(菜单首次).append("\\",");
    json.append("\\"菜单2秒后\\":\\"").append(菜单2秒后).append("\\",");
    json.append("\\"屏蔽含评教\\":").append(屏蔽含评教).append(",");
    json.append("\\"菜单5秒后\\":\\"").append(菜单5秒后).append("\\",");
    json.append("\\"菜单第3次\\":\\"").append(菜单第3次).append("\\",");
    json.append("\\"菜单进展后\\":\\"").append(菜单进展后).append("\\",");
    json.append("\\"单飞_s1正\\":").append(s1 > 0).append(",");
    json.append("\\"单飞_并发被拦\\":").append(并发重入 == -1L).append(",");
    json.append("\\"单飞_错步拒绝\\":").append(!错步校验).append(",");
    json.append("\\"单飞_正确释放\\":").append(正确释放).append(",");
    json.append("\\"单飞_s2递增\\":").append(s2 > s1).append(",");
    json.append("\\"单飞_停止后过期丢弃\\":").append(!停止后过期校验).append(",");
    json.append("\\"强释_空闲返回假\\":").append(!空闲强释).append(",");
    json.append("\\"强释_错号拒释\\":").append(!错号强释 && 在飞仍在).append(",");
    json.append("\\"强释_子窗成功\\":").append(子窗强释成功).append(",");
    json.append("\\"强释_旧回调作废\\":").append(姗姗来迟旧回调被拒).append(",");
    json.append("\\"强释_新令牌立得\\":").append(ds2 > ds1).append(",");
    json.append("\\"强释_错步看门狗拒\\":").append(错步看门狗拒释).append(",");
    json.append("\\"强释_看门狗精准解\\":").append(精准看门狗强释 && ds3 > ds2).append(",");
    json.append("\\"耗时_秒\\":\\"").append(全自动规则引擎.格式化耗时文案(12450L)).append("\\",");
    json.append("\\"耗时_分\\":\\"").append(全自动规则引擎.格式化耗时文案(75000L)).append("\\"");
    json.append("}");
    Files.writeString(输出目录.resolve("规则引擎结果.json"), json.toString(), StandardCharsets.UTF_8);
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
      ['-encoding', 'UTF-8', '-d', 临时目录, 规则引擎源文件, 内核源文件, 导出器源文件],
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
      登录结果检查脚本: 读取('登录结果检查.js'),
      导航脚本: 读取('导航_辅导员.js'),
      导航评教脚本: 读取('导航_老师评教.js'),
      导航屏蔽菜单脚本: 读取('导航_带屏蔽菜单.js'),
      填充不保存脚本: 读取('填充_不保存.js'),
      填充自动保存脚本: 读取('填充_自动保存.js'),
      填充防同档脚本: 读取('填充_防同档.js'),
      点击保存脚本: 读取('点击保存.js'),
      匿名诊断脚本: 读取('匿名诊断.js'),
      登录特殊字符脚本: 读取('登录_特殊字符.js'),
      规则引擎报告: JSON.parse(读取('规则引擎结果.json')),
    };
  } finally {
    fs.rmSync(临时目录, { recursive: true, force: true });
  }
}


/**
 * 动态生成带指定刚提交指纹的导航脚本，用于精确测试 P0-1 同屏旧表与留驻场景。
 */
function 构造带刚提交指纹导航脚本(原导航评教脚本, 刚提交指纹) {
  const 转义 = JSON.stringify(刚提交指纹).slice(1, -1).replace(/'/g, "\\'");
  return 原导航评教脚本.replace("var 刚提交指纹 = '';", `var 刚提交指纹 = '${转义}';`);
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
    this.className = 属性.className || '';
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
    if (属性.alt !== undefined) {
      this.attributes.alt = String(属性.alt);
    }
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

  set textContent(新文本) {
    this.childNodes = [];
    if (新文本 !== undefined && 新文本 !== null && String(新文本).length > 0) {
      this.追加子项(new 模拟文本节点(String(新文本)));
    }
  }

  getAttribute(键名) {
    if (键名 in this.attributes) {
      return this.attributes[键名];
    }
    if (键名 === 'id') return this.id || null;
    if (键名 === 'name') return this.name || null;
    if (键名 === 'type') return this.type || null;
    if (键名 === 'class') return this.className || null;
    if (键名 === 'title') return this.title || null;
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
    readyState: 配置.readyState || 'complete',
    body: null,
    querySelectorAll(选择器) {
      return this.body.querySelectorAll(选择器);
    },
    querySelector(选择器) {
      return this.body.querySelector(选择器);
    },
  };
  文档.body = new 模拟元素('body', {}, 文档);

  const 默认主机 = 配置.origin || 'http://123.184.7.2:6063';
  const 窗口 = {
    document: 文档,
    Event: 模拟事件,
    frames: [],
    location: {
      pathname: 配置.pathname || '/',
      search: 配置.search || '',
      href: 默认主机 + (配置.pathname || '/') + (配置.search || ''),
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
  const 夹具 = 编译并导出测试夹具();
  const 通过清单 = [];

  // 场景 1：正常免验证码 6063 青果登录页（假占位框 + checkrand）
  {
    const { 窗口, 文档, 造 } = 创建模拟窗口({ title: '学工系统登录', pathname: '/' });
    窗口.isxzyzm = false;
    let 提交调用次数 = 0;
    窗口.checkrand = () => {
      提交调用次数++;
    };

    const 假学号 = 造('input', { id: 'username1', type: 'text', value: '用户名' });
    const 真学号 = 造('input', { id: 'username', type: 'text', style: { display: 'none' } });
    const 假密码 = 造('input', { id: 'password1', type: 'text', value: '密码' });
    const 真密码 = 造('input', { id: 'password', type: 'password', style: { display: 'none' } });
    const 验图 = 造('img', { id: 'randpic1', style: { display: 'none' } });
    const 验框 = 造('input', { id: 'randnumber', type: 'text', style: { display: 'none' } });
    const 假验框 = 造('input', { id: 'randnumber1', type: 'text', className: 'tx3 txDisable', disabled: true });
    const 登录按钮 = 造('input', { id: 'login', type: 'button', value: '登录' });
    文档.body.追加子项(假学号, 真学号, 假密码, 真密码, 验图, 验框, 假验框, 登录按钮);

    const 结果 = 在沙箱中执行(夹具.登录脚本, 窗口);
    assert.equal(结果.状态, '已提交');
    assert.equal(假学号.style.display, 'none');
    assert.equal(假密码.style.display, 'none');
    assert.equal(真学号.value, '202600001');
    assert.equal(真密码.value, 'TestPass123');
    assert.ok(真学号.已派发事件.includes('input') && 真学号.已派发事件.includes('change'));
    assert.equal(提交调用次数, 1);
    通过清单.push('场景1：6063 免验证码登录页假框切换、赋值与提交');
  }

  // 场景 2：6063 验证码出现时严格中止提交（覆盖 isxzyzm 与可见 #randpic1）
  {
    for (const 模式 of ['标志开启', '图片可见']) {
      const { 窗口, 文档, 造 } = 创建模拟窗口({ title: '学工系统登录', pathname: '/' });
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

      const 结果 = 在沙箱中执行(夹具.登录脚本, 窗口);
      assert.equal(结果.状态, '需要验证码');
      assert.equal(提交调用次数, 0);
      assert.equal(登录按钮.点击次数, 0);
    }
    通过清单.push('场景2：6063 验证码门禁（isxzyzm / #randpic1 可见）强制中止提交');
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
        筛选单选_未评,
        清空按钮,
        保存按钮,
        分值框表,
        小数分值框,
        综合等级下拉,
        零区间文字框,
      };
    };

    const 场3 = 构建考评场景();
    const 结果3 = 在沙箱中执行(夹具.填充不保存脚本, 场3.顶层.窗口);
    assert.equal(结果3.扫描帧数, 2);
    assert.equal(结果3.填充数字框, 11);
    assert.equal(结果3.填充下拉框, 1);
    assert.equal(结果3.已触发保存, false);
    assert.ok(结果3.表单指纹 && 结果3.表单指纹.includes('/xg/eval_fdy.aspx#'));
    for (const 框 of 场3.分值框表) {
      assert.equal(框.value, '10');
    }
    assert.equal(场3.小数分值框.value, '12.5');
    assert.equal(场3.零区间文字框.value, '');
    assert.equal(场3.综合等级下拉.value, '1');
    assert.equal(场3.学年下拉.value, '2026-1');
    assert.equal(场3.辅导员搜索框.value, '示例辅导员');
    assert.equal(场3.筛选单选_未评.checked, true);
    通过清单.push('场景3：嵌套iframe辅导员考评满额填分、选优秀且顶部干扰项零误改');

    const 场4 = 构建考评场景();
    const 结果4 = 在沙箱中执行(夹具.填充自动保存脚本, 场4.顶层.窗口);
    assert.equal(结果4.已触发保存, true);
    assert.equal(场4.保存按钮.点击次数, 1);
    assert.equal(场4.清空按钮.点击次数, 0);
    assert.equal(在沙箱中执行(夹具.点击保存脚本, 场4.顶层.窗口).已触发保存, true);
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

    const 结果 = 在沙箱中执行(夹具.填充不保存脚本, 窗口);
    assert.equal(结果.填充单选组, 3);
    assert.equal(结果.填充评语, 1);
    assert.equal(组1_优.checked, true);
    assert.equal(组2_超满意.checked, true);
    assert.equal(组3_很称职.checked, true);
    assert.equal(空评语框.value, '老师认真负责，感谢关心！');
    assert.equal(已有评语框.value, '手动写过的评语');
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

    const 结果 = 在沙箱中执行(夹具.匿名诊断脚本, 窗口);
    const 序列化文本 = JSON.stringify(结果);
    assert.equal(结果.诊断版本, '2.1');
    assert.equal(序列化文本.includes('202600001'), false);
    assert.equal(序列化文本.includes('TestPass123'), false);
    assert.equal(序列化文本.includes('示例辅导员'), false);
    assert.equal(序列化文本.includes('secret999'), false);
    通过清单.push('场景6：匿名诊断骨架输出完整且零隐私/零敏感值泄露');
  }

  // 场景 7：辅导员模式导航脚本三级状态跃迁（主控 → 辅导员考评 → 识别考评页）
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

    assert.equal(在沙箱中执行(夹具.导航脚本, 窗口).状态, '已点主控');
    assert.equal(在沙箱中执行(夹具.导航脚本, 窗口).状态, '已点辅导员考评');
    const 第三步 = 在沙箱中执行(夹具.导航脚本, 窗口);
    assert.equal(第三步.状态, '已在考评页');
    assert.ok(第三步.表单指纹 && 第三步.表单指纹.length > 10);
    通过清单.push('场景7：辅导员导航脚本三跳跃迁（主控 → 辅导员考评 → 识别考评页+指纹）');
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

    const 登结果 = 在沙箱中执行(夹具.登录特殊字符脚本, 窗口);
    assert.equal(登结果.状态, '已提交');
    assert.equal(真密码.value, 'P@ss\'\\"</script>99');
    assert.equal(提交数, 1);

    const 填结果 = 在沙箱中执行(夹具.填充不保存脚本, 窗口);
    assert.equal(填结果.填充下拉框, 0);
    assert.equal(排序下拉.value, 'default');
    通过清单.push('场景8：特殊字符密码安全转义与“优先/优化”下拉防误伤');
  }

  // 场景 9：教学评价双步导航（主控 → 教学评价磁贴含副标题）
  {
    const { 窗口, 文档, 造 } = 创建模拟窗口({
      title: '教学综合管理服务平台',
      origin: 'http://123.184.7.2:6062',
      pathname: '/MAINFRM.aspx',
    });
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

    assert.equal(在沙箱中执行(夹具.导航评教脚本, 窗口).状态, '已点主控');
    assert.equal(在沙箱中执行(夹具.导航评教脚本, 窗口).状态, '已点教学评价');
    assert.equal(教学评价点击次数, 1);
    通过清单.push('场景9：教学评价导航精准跃迁（主控 → 教学评价磁贴）');
  }

  // 场景 10：待评课程列表跳过已评行、点第一门未评最右侧「评价」与清空态元数据
  {
    const { 窗口, 文档, 造 } = 创建模拟窗口({
      title: '学生教学评价',
      origin: 'http://123.184.7.2:6062',
      pathname: '/jw/jxpj_list.aspx',
    });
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

    const 列表结果 = 在沙箱中执行(夹具.导航评教脚本, 窗口);
    assert.equal(列表结果.状态, '已点课程评价');
    assert.equal(列表结果.剩余门数, 2);
    assert.equal(列表结果.课程名, '高等数学');
    assert.equal(课1评价钮.点击次数, 1);
    assert.equal(菜单误点数, 0);

    课1评价钮.style.display = 'none';
    课2评价钮.style.display = 'none';
    const 清空结果 = 在沙箱中执行(夹具.导航评教脚本, 窗口);
    assert.equal(清空结果.状态, '全部评完');
    assert.equal(清空结果.文档全部就绪, true);
    assert.equal(清空结果.已评行数, 1);
    assert.equal(菜单误点数, 0);
    通过清单.push('场景10：待评课程列表跳过已评行点击第一门未评「评价」及清空态识别');
  }

  // 场景 11：矩阵量表光秃秃 radio 按表头 th 列对齐选最优（支持 colspan + rowspan）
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
      const 选非常满意 = 造('input', { type: 'radio', name: `mq_${题号}`, value: '1' });
      const 选满意 = 造('input', { type: 'radio', name: `mq_${题号}`, value: '2' });
      const 选一般 = 造('input', { type: 'radio', name: `mq_${题号}`, value: '3' });
      const 选不满意 = 造('input', { type: 'radio', name: `mq_${题号}`, value: '4' });
      行数组.push({ 选非常满意, 选满意 });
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

    assert.equal(在沙箱中执行(夹具.导航评教脚本, 窗口).状态, '已在评教页');
    const 填充态 = 在沙箱中执行(夹具.填充不保存脚本, 窗口);
    assert.equal(填充态.填充单选组, 3);
    for (const 行 of 行数组) {
      assert.equal(行.选非常满意.checked, true);
      assert.equal(行.选满意.checked, false);
    }
    通过清单.push('场景11：矩阵量表无文字 radio 跨 colspan/rowspan 表头列对齐选最优');
  }

  // 场景 12：防“全选一样”拦截微调（最后 1 题略降半档：单选 + 下拉 + 数字框全覆盖）
  {
    const { 窗口, 文档, 造 } = 创建模拟窗口({ title: '防全选同档测试', pathname: '/jw/pj_anti.aspx' });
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
      单选行.push({ 最高, 次优 });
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

    const 下拉1 = 造('select', { name: 'sel_1', value: '' }, [
      造('option', { value: '', text: '请选择' }),
      造('option', { value: 'A', text: '优秀' }),
      造('option', { value: 'B', text: '良好' }),
    ]);
    const 下拉2 = 造('select', { name: 'sel_2', value: '' }, [
      造('option', { value: '', text: '请选择' }),
      造('option', { value: 'A', text: '优秀' }),
      造('option', { value: 'B', text: '良好' }),
    ]);

    const 分框1 = 造('input', { type: 'text', name: 'n1' });
    const 分框2 = 造('input', { type: 'text', name: 'n2' });
    const 分框3 = 造('input', { type: 'text', name: 'n3' });
    const 分数表 = 造('table', {}, [
      造('tr', {}, [造('td', { text: '0.00-10.00' }), 造('td', {}, [分框1])]),
      造('tr', {}, [造('td', { text: '0.00-10.00' }), 造('td', {}, [分框2])]),
      造('tr', {}, [造('td', { text: '0.00-10.00' }), 造('td', {}, [分框3])]),
    ]);
    文档.body.追加子项(单选表, 下拉1, 下拉2, 分数表);

    const 结果 = 在沙箱中执行(夹具.填充防同档脚本, 窗口);
    assert.equal(结果.防同档微调数, 3);
    assert.equal(单选行[2].次优.checked, true);
    assert.equal(下拉2.value, 'B');
    assert.equal(分框3.value, '9');
    通过清单.push('场景12：防“全选一样”微调最后 1 题略降半档（单选/下拉/数字框全覆盖）');
  }

  // 场景 13：教学评价交卷按钮精准识别
  {
    for (const 按钮文案 of ['提交评价', '提交评教', '确定提交', '确认并提交', '保存并提交']) {
      const { 窗口, 文档, 造 } = 创建模拟窗口({ title: '评教交卷测试', pathname: '/jw/pj_sub.aspx' });
      const 暂存钮 = 造('button', { text: '暂存' });
      const 返回钮 = 造('button', { text: '返回' });
      const 交卷钮 = 造('button', { text: 按钮文案 });
      文档.body.追加子项(暂存钮, 返回钮, 交卷钮);

      const 结果 = 在沙箱中执行(夹具.点击保存脚本, 窗口);
      assert.equal(结果.已触发保存, true);
      assert.equal(交卷钮.点击次数, 1);
      assert.equal(暂存钮.点击次数, 0);
    }
    通过清单.push('场景13：教学评价交卷按钮精准识别（提交评价/提交评教/确认并提交/保存并提交）');
  }

  // 场景 14：验证码输入框 #randnumber 可见门禁专项中止验证
  {
    const { 窗口, 文档, 造 } = 创建模拟窗口({ title: '教务新站登录', pathname: '/jw/login.aspx' });
    let 提交数 = 0;
    窗口.checkrand = () => {
      提交数++;
    };
    const 真学号 = 造('input', { id: 'username', type: 'text' });
    const 真密码 = 造('input', { id: 'password', type: 'password' });
    const 验证码框 = 造('input', { id: 'randnumber', type: 'text' });
    const 登录钮 = 造('button', { id: 'login', text: '登录' });
    文档.body.追加子项(真学号, 真密码, 验证码框, 登录钮);

    const 结果 = 在沙箱中执行(夹具.登录脚本, 窗口);
    assert.equal(结果.状态, '需要验证码');
    assert.equal(提交数, 0);
    assert.equal(登录钮.点击次数, 0);
    通过清单.push('场景14：#randnumber 验证码框可见门禁强制中止提交');
  }

  // 场景 15：双端口隔离迁移与主机端口匹配
  {
    const 报 = 夹具.规则引擎报告;
    assert.equal(报.迁移_旧6063_老师, 'http://123.184.7.2:6062/');
    assert.equal(报.迁移_旧6063_辅导员, 'http://123.184.7.2:6063/');
    assert.equal(报.迁移_旧6062_辅导员, 'http://123.184.7.2:6063/');
    assert.equal(报.迁移_外校自定义_老师, 'https://jw.example.edu.cn/login');
    assert.equal(报.匹配_6062子路径, true);
    assert.equal(报.匹配_6062对比6063, false);
    assert.equal(报.短标识_6062, '6062');
    assert.equal(报.短标识_6063, '6063');
    assert.equal(报.耗时_秒, '12.5秒');
    assert.equal(报.耗时_分, '1分15秒');
    通过清单.push('场景15：双端口独立迁移防串线（6062/6063 严格隔离 + 外校域名保留）');
  }

  // 场景 16：6062 教务登录页完整适配与 5 种验证码/短信门禁强制中止
  {
    const 构建6062登录页 = () => {
      const 夹 = 创建模拟窗口({
        title: 'KINGOSOFT高校智慧校园教学综合服务平台',
        origin: 'http://123.184.7.2:6062',
        pathname: '/cas/login.action',
      });
      夹.窗口.yzmbt = '0';
      let checkpwd次数 = 0;
      let checkrand次数 = 0;
      夹.窗口.checkpwd = () => {
        checkpwd次数++;
      };
      夹.窗口.checkrand = () => {
        checkrand次数++;
      };
      const hidFlag = 夹.造('input', { id: 'hid_flag', type: 'hidden', value: '1' });
      const 假账号 = 夹.造('input', { id: 'username1', type: 'text', value: '账号' });
      const 真账号 = 夹.造('input', { id: 'username', type: 'text', style: { display: 'none' } });
      const 假密码 = 夹.造('input', { id: 'password1', type: 'text', value: '密码' });
      const 真密码 = 夹.造('input', { id: 'password', type: 'password', style: { display: 'none' } });
      const 假验框 = 夹.造('input', { id: 'randnumber1', type: 'text', className: 'tx3 txDisable', disabled: true });
      const 真验框 = 夹.造('input', { id: 'randnumber', type: 'text', style: { display: 'none' } });
      const 验图 = 夹.造('img', { id: 'randpic', style: { display: 'none' } });
      const 登录钮 = 夹.造('input', { id: 'login', type: 'button', value: '' });
      夹.文档.body.追加子项(hidFlag, 假账号, 真账号, 假密码, 真密码, 假验框, 真验框, 验图, 登录钮);
      return { ...夹, hidFlag, 假验框, 验图, 登录钮, 获取次数: () => ({ checkpwd次数, checkrand次数 }) };
    };

    const 正常6062 = 构建6062登录页();
    assert.equal(在沙箱中执行(夹具.登录脚本, 正常6062.窗口).状态, '已提交');
    assert.equal(正常6062.获取次数().checkpwd次数, 1);
    assert.equal(正常6062.获取次数().checkrand次数, 1);

    for (const 变体 of ['yzmbt=1', 'hid_flag置空', 'randpic可见', 'randnumber1启用', 'ymPrompt短信验证码']) {
      const 场景 = 构建6062登录页();
      if (变体 === 'yzmbt=1') 场景.窗口.yzmbt = '1';
      if (变体 === 'hid_flag置空') 场景.hidFlag.value = '';
      if (变体 === 'randpic可见') 场景.验图.style.display = '';
      if (变体 === 'randnumber1启用') {
        场景.假验框.disabled = false;
        场景.假验框.className = 'tx3';
      }
      if (变体 === 'ymPrompt短信验证码') {
        场景.文档.body.追加子项(场景.造('div', { id: 'ym-window', text: '输入手机短信验证码' }));
      }
      assert.equal(在沙箱中执行(夹具.登录脚本, 场景.窗口).状态, '需要验证码');
      assert.equal(场景.获取次数().checkrand次数, 0);
    }
    通过清单.push('场景16：6062 教务登录页完整适配与 5 种验证码/短信门禁强制中止');
  }

  // 场景 17：登录结果快探（已登录跳过 / 白屏加载中 / 密码报错快捕 / 登录中 / 验证码）
  {
    const 主页 = 创建模拟窗口({ title: '教学综合平台主页', pathname: '/MAINFRM.aspx' });
    主页.文档.body.追加子项(主页.造('a', { text: '主控' }));
    assert.equal(在沙箱中执行(夹具.登录结果检查脚本, 主页.窗口).状态, '已登录');

    const 白屏页 = 创建模拟窗口({ title: '', pathname: '/' });
    assert.equal(在沙箱中执行(夹具.登录结果检查脚本, 白屏页.窗口).状态, '加载中');

    const 报错页 = 创建模拟窗口({ title: '登录', pathname: '/' });
    报错页.文档.body.追加子项(
      报错页.造('input', { id: 'username', type: 'text' }),
      报错页.造('input', { id: 'login', type: 'button' }),
      报错页.造('label', { id: 'msg', text: '账号或密码有误!' })
    );
    const 报错态 = 在沙箱中执行(夹具.登录结果检查脚本, 报错页.窗口);
    assert.equal(报错态.状态, '登录失败');
    assert.equal(报错态.报错文案, '账号或密码有误!');

    const 过渡页 = 创建模拟窗口({ title: '登录', pathname: '/' });
    过渡页.文档.body.追加子项(
      过渡页.造('input', { id: 'username', type: 'text' }),
      过渡页.造('input', { id: 'login', type: 'button' }),
      过渡页.造('label', { id: 'msg', text: '正在登录......' })
    );
    assert.equal(在沙箱中执行(夹具.登录结果检查脚本, 过渡页.窗口).状态, '登录中');
    通过清单.push('场景17：登录结果快探（已登录跳过 / 白屏防误判 / 密码错快捕 / 登录中）');
  }

  // 场景 18：全自动智能弹窗分类基础覆盖
  {
    const 报 = 夹具.规则引擎报告;
    assert.equal(报.弹窗_确认提交, '自动确认并继续');
    assert.equal(报.弹窗_保存成功, '自动确认并推进完成');
    assert.equal(报.弹窗_评价成功, '自动确认并推进完成');
    assert.equal(报.弹窗_全选一样_可自愈, '自动确认并微调重试');
    assert.equal(报.弹窗_全选一样_不可自愈, '自动关闭并停止报错');
    assert.equal(报.弹窗_密码错, '自动关闭并停止报错');
    assert.equal(报.弹窗_未填必填, '自动关闭并停止报错');
    assert.equal(报.弹窗_高危确认, '交由人工弹窗');
    assert.equal(报.弹窗_未知确认, '交由人工弹窗');
    assert.equal(报.弹窗_普通通知, '自动确认并继续');
    通过清单.push('场景18：全自动弹窗分类引擎 10 类基础策略覆盖');
  }

  // 场景 19：防死循环熔断器基础覆盖
  {
    const 报 = 夹具.规则引擎报告;
    assert.equal(报.熔断_f1尝试1, true);
    assert.equal(报.熔断_f1自愈1, true);
    assert.equal(报.熔断_f1尝试2, true);
    assert.equal(报.熔断_f1自愈2, false);
    assert.equal(报.熔断_f1尝试3, false);
    assert.equal(报.熔断_f1记功1, true);
    assert.equal(报.熔断_f1记功重复, false);
    assert.equal(报.熔断_f1已成, true);
    assert.equal(报.熔断_f2尝试1, true);
    assert.equal(报.熔断_f2可自愈, true);
    assert.equal(报.熔断_已完成数, 2);
    assert.equal(报.熔断_无进展触发步, 8);
    通过清单.push('场景19：全自动熔断器（同表上限/单次自愈/成功去重/无进展熔断）');
  }

  // 场景 20：表单脱敏指纹基础区分与零隐私泄露
  {
    const 造课程表单 = (课程名, 查询串) => {
      const 夹 = 创建模拟窗口({
        title: `教学评价 - ${课程名}`,
        origin: 'http://123.184.7.2:6062',
        pathname: '/jw/jxpj_form.aspx',
        search: 查询串,
      });
      夹.文档.body.追加子项(
        夹.造('h3', { text: `当前评价课程：${课程名}` }),
        夹.造('div', {}, [
          夹.造('input', { type: 'radio', name: 'q1', value: '1' }), '非常满意',
          夹.造('input', { type: 'radio', name: 'q2', value: '1' }), '非常满意',
        ])
      );
      return 夹;
    };

    const 指纹A1 = 在沙箱中执行(夹具.导航评教脚本, 造课程表单('中药学', '?kcdm=ZY001&stu=202600001').窗口).表单指纹;
    const 指纹A2 = 在沙箱中执行(夹具.导航评教脚本, 造课程表单('中药学', '?kcdm=ZY001&stu=202600001').窗口).表单指纹;
    const 指纹B = 在沙箱中执行(夹具.导航评教脚本, 造课程表单('方剂学', '?kcdm=FJ002&stu=202600001').窗口).表单指纹;

    assert.equal(指纹A1, 指纹A2);
    assert.notEqual(指纹A1, 指纹B);
    assert.equal(指纹A1.includes('202600001'), false);
    assert.equal(指纹A1.includes('中药学'), false);
    通过清单.push('场景20：表单双段单向脱敏指纹精准区分不同课程且零隐私泄露');
  }

  // 场景 21：辅导员待评列表连评 + 6062 折叠父菜单与回执页「继续评价」兜底
  {
    const 辅列 = 创建模拟窗口({ title: '辅导员考评列表', pathname: '/xg/fdy_list.aspx' });
    const 考评钮 = 辅列.造('a', { text: '考评' });
    辅列.文档.body.追加子项(
      辅列.造('table', {}, [
        辅列.造('tr', {}, [辅列.造('th', { text: '辅导员' }), 辅列.造('th', { text: '操作' })]),
        辅列.造('tr', {}, [辅列.造('td', { text: '示例班导' }), 辅列.造('td', {}, [考评钮])]),
      ])
    );
    assert.equal(在沙箱中执行(夹具.导航脚本, 辅列.窗口).状态, '已点考评项');
    考评钮.style.display = 'none';
    assert.equal(在沙箱中执行(夹具.导航脚本, 辅列.窗口).状态, '全部评完');

    const 折叠页 = 创建模拟窗口({ title: '教务门户', origin: 'http://123.184.7.2:6062', pathname: '/MAIN.aspx' });
    const 父菜单 = 折叠页.造('a', { text: '教学评估' });
    折叠页.文档.body.追加子项(父菜单);
    assert.equal(在沙箱中执行(夹具.导航评教脚本, 折叠页.窗口).状态, '已点教学评价');

    const 回执页 = 创建模拟窗口({ title: '评价结果', origin: 'http://123.184.7.2:6062', pathname: '/jw/done.aspx' });
    const 继续钮 = 回执页.造('button', { text: '继续评价' });
    回执页.文档.body.追加子项(回执页.造('p', { text: '评价已提交' }), 继续钮);
    assert.equal(在沙箱中执行(夹具.导航评教脚本, 回执页.窗口).状态, '已点返回列表');
    通过清单.push('场景21：辅导员待评列表连评 + 折叠父菜单与回执页「继续评价」兜底');
  }

  // ==================== 盲审缺陷根治专项测试（场景 22–28） ====================

  // 场景 22（P0-1 专项）：同屏多帧旧表+未评列表时优先切下一门；单帧旧表未跳走返回「刚提交表未离开」绝不假通关
  {
    const 顶层 = 创建模拟窗口({ title: '教学评价框架', origin: 'http://123.184.7.2:6062', pathname: '/MAIN.aspx' });
    const 左列表帧 = 创建模拟窗口({ title: '课程列表', origin: 'http://123.184.7.2:6062', pathname: '/jw/list.aspx' });
    const 右表单帧 = 创建模拟窗口({ title: '评教表', origin: 'http://123.184.7.2:6062', pathname: '/jw/form.aspx' });

    const 下一门按钮 = 左列表帧.造('a', { text: '评价' });
    左列表帧.文档.body.追加子项(
      左列表帧.造('table', {}, [
        左列表帧.造('tr', {}, [左列表帧.造('th', { text: '课程名称' }), 左列表帧.造('th', { text: '操作' })]),
        左列表帧.造('tr', {}, [左列表帧.造('td', { text: '方剂学' }), 左列表帧.造('td', {}, [下一门按钮])]),
      ])
    );

    右表单帧.文档.body.追加子项(
      右表单帧.造('h3', { text: '课程：中药学' }),
      右表单帧.造('div', {}, [
        右表单帧.造('input', { type: 'radio', name: 'q1', value: '1' }), '非常满意',
        右表单帧.造('input', { type: 'radio', name: 'q2', value: '1' }), '非常满意',
      ])
    );

    const 帧左 = 顶层.造('iframe', { id: 'fList' });
    帧左.contentWindow = 左列表帧.窗口;
    const 帧右 = 顶层.造('iframe', { id: 'fForm' });
    帧右.contentWindow = 右表单帧.窗口;
    顶层.文档.body.追加子项(帧左, 帧右);

    // 先拿刚提交的旧表指纹
    const 首探 = 在沙箱中执行(夹具.导航评教脚本, 顶层.窗口);
    assert.equal(首探.状态, '已在评教页');
    const 旧指纹 = 首探.表单指纹;

    // 传入刚提交指纹：同屏左列表有未评《方剂学》时必须优先点下一门，绝不假通关
    const 带旧指纹导航 = 构造带刚提交指纹导航脚本(夹具.导航评教脚本, 旧指纹);
    const 同屏续评 = 在沙箱中执行(带旧指纹导航, 顶层.窗口);
    assert.equal(同屏续评.状态, '已点课程评价', '同屏旧表+待评列表必须优先点下一门');
    assert.equal(同屏续评.课程名, '方剂学');
    assert.equal(下一门按钮.点击次数, 1);

    // 隐藏左列表仅留刚提交的旧表（无返回按钮）：必须返回「刚提交表未离开」，严禁直接吐「全部评完」
    下一门按钮.style.display = 'none';
    const 留驻态 = 在沙箱中执行(带旧指纹导航, 顶层.窗口);
    assert.equal(留驻态.状态, '刚提交表未离开');
    assert.notEqual(留驻态.状态, '全部评完');
    通过清单.push('场景22（P0-1）：同屏多帧旧表优先切下一门 + 刚提交旧表留驻绝不提前假通关');
  }

  // 场景 23（P0-2 专项）：指纹彻底免疫动态总分/已答数变化 & 600字长须知下仍凭 hidden 域区分不同课程
  {
    const 长须知 = '请同学们认真阅读评教须知：本评价完全匿名，请客观公正地对任课教师的课堂教学态度、教学内容、教学方法与育人成效进行评价。'.repeat(12);
    assert.ok(长须知.length > 500, '夹具须知应超过 500 字远超旧 260 字切片');

    const 造带须知与动态总分表单 = (课程码, 动态分文案, 时间戳) => {
      const 夹 = 创建模拟窗口({
        title: '教学质量评价表',
        origin: 'http://123.184.7.2:6062',
        pathname: '/jw/pj_form.aspx',
        search: `?xnxq=20261&t=${时间戳}`,
      });
      const 动态总分条 = 夹.造('div', { id: 'sumBar', text: 动态分文案 });
      const 隐藏课码 = 夹.造('input', { type: 'hidden', name: 'kcdm', value: 课程码 });
      const 隐藏动态分 = 夹.造('input', { type: 'hidden', name: 'totalScore', value: 动态分文案 });
      夹.文档.body.追加子项(
        夹.造('p', { text: 长须知 }),
        动态总分条,
        隐藏课码,
        隐藏动态分,
        夹.造('div', {}, [
          夹.造('input', { type: 'radio', name: 'item_1', value: '1' }), '非常满意',
          夹.造('input', { type: 'radio', name: 'item_2', value: '1' }), '非常满意',
        ])
      );
      return 夹;
    };

    const 同课填前 = 造带须知与动态总分表单('KC_A01', '当前得分：0分，已答 0/10', '10001');
    const 同课填后 = 造带须知与动态总分表单('KC_A01', '当前得分：100分，已答 10/10', '99999');
    const 另课 = 造带须知与动态总分表单('KC_B02', '当前得分：0分，已答 0/10', '10001');

    const 指纹填前 = 在沙箱中执行(夹具.导航评教脚本, 同课填前.窗口).表单指纹;
    const 指纹填后 = 在沙箱中执行(夹具.导航评教脚本, 同课填后.窗口).表单指纹;
    const 指纹另课 = 在沙箱中执行(夹具.导航评教脚本, 另课.窗口).表单指纹;

    assert.equal(指纹填前, 指纹填后, '填分后动态总分/已答数与时间戳变化绝不能导致指纹突变');
    assert.notEqual(指纹填前, 指纹另课, '页头有 600+ 字相同须知时仍必须靠 hidden 课程码精准区分两门课');
    assert.equal(指纹填前.includes('KC_A01'), false, 'hidden 课程码仅进单向哈希绝不明文暴露');
    通过清单.push('场景23（P0-2）：指纹免疫动态总分/时间戳突变 & 长须知下凭 hidden 域精准区分不同课');
  }

  // 场景 24（P0-3 专项）：严防空筛选条/AJAX 加载中瞬间假通关 + 连续 3 次/明确空态 2 次稳定确认
  {
    // A. 仅有「限未提交」筛选条但无业务表格 → 绝不可瞬间判「全部评完」
    const 仅筛选页 = 创建模拟窗口({ title: '教学评价', origin: 'http://123.184.7.2:6062', pathname: '/jw/list.aspx' });
    仅筛选页.文档.body.追加子项(仅筛选页.造('div', {}, [仅筛选页.造('span', { text: '限未提交' })]));
    assert.equal(在沙箱中执行(夹具.导航评教脚本, 仅筛选页.窗口).状态, '等待加载');

    // B. 有表头但页面处于加载中（可见“正在加载中...”或 readyState=interactive）→ 必须返回「等待加载」
    const 加载中列表 = 创建模拟窗口({
      title: '教学评价',
      origin: 'http://123.184.7.2:6062',
      pathname: '/jw/list.aspx',
      readyState: 'complete',
    });
    加载中列表.文档.body.追加子项(
      加载中列表.造('table', {}, [
        加载中列表.造('tr', {}, [加载中列表.造('th', { text: '课程名称' }), 加载中列表.造('th', { text: '操作' })]),
      ]),
      加载中列表.造('div', { text: '数据加载中，请稍候...' })
    );
    assert.equal(在沙箱中执行(夹具.导航评教脚本, 加载中列表.窗口).状态, '等待加载');

    // C. Java 规则引擎连续确认门槛（无明确文案需 3 次；有明确空态文案需 2 次）
    const 报 = 夹具.规则引擎报告;
    assert.equal(报.空未就绪, false);
    assert.equal(报.空普1, false);
    assert.equal(报.空普2, false);
    assert.equal(报.空普3, true, '无明确空态文案需连续 3 次稳定确认才通关');
    assert.equal(报.空明1, false);
    assert.equal(报.空明2, true, '有明确空态文案需连续 2 次稳定确认才通关');
    通过清单.push('场景24（P0-3）：禁止筛选字样/加载中瞬间假通关 + 3次/2次稳定空列表确认');
  }

  // 场景 25（P0-4 专项）：菜单 4.5s 冷却屏蔽防冲断右侧 iframe + 同菜单上限 2 次 + 实质进展才重置
  {
    const 报 = 夹具.规则引擎报告;
    assert.equal(报.菜单首次, '允许点击');
    assert.equal(报.菜单2秒后, '冷却等待中');
    assert.equal(报.屏蔽含评教, true);
    assert.equal(报.菜单5秒后, '允许点击');
    assert.equal(报.菜单第3次, '达到点击上限', '同菜单超过 2 次必须熔断防死循环');
    assert.equal(报.菜单进展后, '允许点击', '实质进展后才重新放开菜单限流');

    // JS 层核验：当 menu:教学评价 在屏蔽集中时，绝不触发 .click() 并返回「菜单冷却等待」
    const { 窗口, 文档, 造 } = 创建模拟窗口({ title: '教务门户', origin: 'http://123.184.7.2:6062', pathname: '/MAIN.aspx' });
    const 菜单项 = 造('a', { text: '教学评价' });
    文档.body.追加子项(菜单项);
    const 冷却结果 = 在沙箱中执行(夹具.导航屏蔽菜单脚本, 窗口);
    assert.equal(冷却结果.状态, '菜单冷却等待');
    assert.equal(冷却结果.菜单键, 'menu:教学评价');
    assert.equal(菜单项.点击次数, 0, '冷却期内绝不可重复点击左侧菜单冲断右侧 iframe');
    通过清单.push('场景25（P0-4）：菜单 4.5s 冷却屏蔽防冲断 iframe + 累计 2 次上限熔断');
  }

  // 场景 26（P0-5 专项）：单飞任务协调器严防并发双发登录与过期回调重入
  {
    const 报 = 夹具.规则引擎报告;
    assert.equal(报.单飞_s1正, true);
    assert.equal(报.单飞_并发被拦, true, '在飞期间并发申请必须返回 -1 拦截双发');
    assert.equal(报.单飞_错步拒绝, true);
    assert.equal(报.单飞_正确释放, true);
    assert.equal(报.单飞_s2递增, true);
    assert.equal(报.单飞_停止后过期丢弃, true);
    通过清单.push('场景26（P0-5）：单飞任务协调器严防并发双发 checkrand 与过期回调');
  }

  // 场景 27（P1-7 专项）：confirm 遇报错/全选一样必 cancel + 放行“核对是否有误，确认提交吗？”
  {
    const 报 = 夹具.规则引擎报告;
    assert.equal(报.核对提交确认_动作, '自动确认并继续', '“核对是否有误，确认提交吗？”绝不可被误杀');
    assert.equal(报.核对提交确认_取消, false);
    assert.equal(报.全选一样确认_动作, '自动确认并微调重试');
    assert.equal(报.全选一样确认_取消, true, 'confirm 遇全选一样警告必须 cancel 绝不强交');
    assert.equal(报.未填强交确认_动作, '自动关闭并停止报错');
    assert.equal(报.未填强交确认_取消, true, 'confirm 遇未填必填警告必须 cancel 绝不强交');
    assert.equal(报.请填完整提示_动作, '自动关闭并停止报错');
    assert.equal(报.请填完整提示_取消, false);
    通过清单.push('场景27（P1-7）：onJsConfirm 遇报错/全选一样必 cancel + 防误杀正向核对确认窗');
  }

  // 场景 28（P1-8 专项）：登录探测去 #login 硬编码 + 待评列表 td[onclick]/img[onclick]/进行评价/未提交
  {
    // A. 无 #login 的标准登录页：准确识别在登录页且可正常提交
    const 无id登录 = 创建模拟窗口({ title: '统一认证登录', pathname: '/auth/login' });
    const 账号框 = 无id登录.造('input', { name: 'yhmc', type: 'text' });
    const 密码框 = 无id登录.造('input', { name: 'yhmm', type: 'password' });
    const 提交钮 = 无id登录.造('button', { type: 'submit', text: '登 录' });
    无id登录.文档.body.追加子项(账号框, 密码框, 提交钮);

    assert.equal(在沙箱中执行(夹具.登录结果检查脚本, 无id登录.窗口).状态, '在登录页', '无 #login 登录页绝不可误判已登录');
    assert.equal(在沙箱中执行(夹具.登录脚本, 无id登录.窗口).状态, '已提交');
    assert.equal(账号框.value, '202600001');
    assert.equal(密码框.value, 'TestPass123');
    assert.equal(提交钮.点击次数, 1);

    // B. 待评列表补全载体：td[onclick]("进行评价") / span[onclick]("未提交") / img[onclick](alt="去评价")
    const 列表页 = 创建模拟窗口({ title: '评教列表', origin: 'http://123.184.7.2:6062', pathname: '/jw/list.aspx' });
    const 按钮1 = 列表页.造('td', { text: '进行评价', onclick: () => {} });
    const 按钮2 = 列表页.造('span', { text: '未提交', onclick: () => {} });
    const 按钮3 = 列表页.造('img', { alt: '去评价', onclick: () => {} });
    列表页.文档.body.追加子项(
      列表页.造('table', {}, [
        列表页.造('tr', {}, [列表页.造('th', { text: '课程名称' }), 列表页.造('th', { text: '状态' }), 列表页.造('th', { text: '操作' })]),
        列表页.造('tr', {}, [列表页.造('td', { text: '中医诊断学' }), 列表页.造('td', { text: '未提交' }), 按钮1]),
        列表页.造('tr', {}, [列表页.造('td', { text: '温病学' }), 列表页.造('td', {}, [按钮2]), 列表页.造('td', { text: '-' })]),
        列表页.造('tr', {}, [列表页.造('td', { text: '金匮要略' }), 列表页.造('td', { text: '未评' }), 列表页.造('td', {}, [按钮3])]),
      ])
    );

    const 命中1 = 在沙箱中执行(夹具.导航评教脚本, 列表页.窗口);
    assert.equal(命中1.状态, '已点课程评价');
    assert.equal(命中1.剩余门数, 3);
    assert.equal(按钮1.点击次数, 1);

    按钮1.style.display = 'none';
    const 命中2 = 在沙箱中执行(夹具.导航评教脚本, 列表页.窗口);
    assert.equal(命中2.状态, '已点课程评价');
    assert.equal(按钮2.点击次数, 1);

    按钮2.style.display = 'none';
    const 命中3 = 在沙箱中执行(夹具.导航评教脚本, 列表页.窗口);
    assert.equal(命中3.状态, '已点课程评价');
    assert.equal(按钮3.点击次数, 1);
    通过清单.push('场景28（P1-8）：去 #login 硬编码登录识别 + td/span/img[onclick] 与“进行评价/未提交”命中');
  }

  // 场景 29（P0 子窗销毁/看门狗防单飞死锁专项）：强制释放后旧回调作废且新步骤立得令牌
  {
    const 报 = 夹具.规则引擎报告;
    assert.equal(报.强释_空闲返回假, true, '非在飞态调用强制释放应返回 false');
    assert.equal(报.强释_错号拒释, true, '错误运行号绝不能误释放当前在飞锁');
    assert.equal(报.强释_子窗成功, true, '子窗销毁时应成功强制释放当前在飞调用');
    assert.equal(报.强释_旧回调作废, true, '强制释放后姗姗来迟的旧步序号回调必须被丢弃');
    assert.equal(报.强释_新令牌立得, true, '解除死锁后后续寻路步骤必须立刻拿到新单飞令牌');
    assert.equal(报.强释_错步看门狗拒, true, '看门狗步序号不匹配时绝不可误释放');
    assert.equal(报.强释_看门狗精准解, true, '8 秒看门狗命中指定卡死步后应精准解锁并允许新步推进');
    通过清单.push('场景29（P0 死锁根治）：子窗销毁强制解锁 + 看门狗精准释锁且旧回调自动作废');
  }

  console.log(`✅ 全部 ${通过清单.length}/${通过清单.length} 项考评内核与全自动规则引擎联合测试通过！`);
  for (const 条目 of 通过清单) {
    console.log(`  - ${条目}`);
  }
}

运行全部测试();
