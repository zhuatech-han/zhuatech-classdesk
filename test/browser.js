import { chromium } from "playwright";
import { base, env, password } from "./client.js";
import { mkdirSync } from "node:fs";
import assert from "node:assert/strict";
const browser = await chromium.launch({
  channel: process.env.CHANNEL || "msedge",
});
const errors = [];
mkdirSync("review/screens", { recursive: true });
const p = await browser.newPage({
  viewport: { width: 1440, height: 900 },
  locale: "zh-CN",
  timezoneId: "Asia/Shanghai",
});
p.setDefaultTimeout(6000);
p.on("pageerror", (e) => errors.push(e.message));
const btn = (name, scope = p) =>
  scope.getByRole("button", { name, exact: true }).first();
const click = async (name, scope) => btn(name, scope).click();
const shot = async (name) => {
  await p.evaluate(() => document.fonts.ready);
  await p.waitForTimeout(170);
  await p.screenshot({ path: "review/screens/" + name + ".png" });
};
const loaded = async () => {
  await p.locator(".pager").waitFor();
  await p.locator(".loading").waitFor({ state: "hidden" });
};
const goto = async (name) => {
  if (p.viewportSize().width <= 720) await click("菜单");
  await click(name, p.locator("nav"));
  await loaded();
};
async function login(student = false, coach = false) {
  await p.goto(base + (student ? "/" : "/admin.html"));
  await btn("登录").waitFor({ state: "visible" });
  await p.locator(".login-content button:enabled").waitFor();
  await shot(student ? "student-login" : "admin-login");
  await p
    .getByLabel("账号")
    .fill(student ? "learner8" : coach ? "coach0" : "admin");
  await p
    .getByLabel("密码")
    .fill(student || coach ? password : env.ADMIN_PASSWORD);
  await click("登录");
  await loaded();
}
const widths = [1440, 1366, 768, 721, 720, 421, 420, 390, 360, 320];
const size = (width) =>
  p.setViewportSize({
    width,
    height: { 1440: 900, 1366: 768, 390: 844, 360: 800 }[width] || 830,
  });
const fit = async () =>
  assert(
    await p.evaluate(
      () =>
        document.documentElement.scrollWidth <= innerWidth &&
        [...document.querySelectorAll("dialog[open]")].every(
          (d) => d.scrollWidth <= d.clientWidth + 1,
        ),
    ),
    "overflow " + p.viewportSize().width,
  );
const text = async (s) => p.getByText(s, { exact: true }).first().waitFor();
const logout = async () => {
  await click("退出");
  await btn("登录").waitFor();
};
const drawer = p.locator(".record-drawer");
const editor = p.locator(".editor");
const list = () =>
  p.locator(p.viewportSize().width <= 720 ? "article" : "tbody tr");
const row = (s) => list().filter({ hasText: s }).first();
try {
  console.log("Edge/Chromium", browser.version());
  await login();
  if (process.env.PREVIEW) {
    for (const w of widths) {
      await size(w);
      await shot("preview-" + w);
    }
    await logout();
    await login(true);
    for (const w of widths) {
      await size(w);
      await shot("preview-student-" + w);
    }
    await browser.close();
    process.exit(0);
  }
  for (let w of widths) {
    await size(w);
    await fit();
    assert.equal(await p.locator(".mobile-record-list").isVisible(), w <= 720);
    await shot("schedule-" + w);
  }
  await size(1440);
  await click("下一页");
  await loaded();
  await click("上一页");
  await loaded();
  await p.getByLabel("关键词").fill("节奏单车");
  await p.getByLabel("关键词").press("Enter");
  await loaded();
  await click("详情", row("向阳教室").or(row("风庭单车房")).first());
  await drawer.waitFor();
  await shot("lesson");
  await click("关闭详情");
  await click("重置");
  await loaded();
  await click("排课");
  await editor.locator("button.primary:enabled").waitFor();
  await shot("schedule-editor");
  await click("关闭");
  await p.route(
    "**/api/page?*",
    (r) => r.fulfill({ status: 503, body: "{}" }),
    { times: 1 },
  );
  await click("查询");
  await btn("重试").waitFor();
  await shot("retry");
  await click("重试");
  await loaded();
  for (let [name, key] of Object.entries({
    预约记录: "roster",
    教室座位: "rooms",
    学员与教练: "users",
    课程卡: "passes",
    扣退明细: "entries",
    课程授权: "permits",
    固定约课: "repeat",
    日报: "daily",
    月报: "monthly",
    操作审计: "audit",
  })) {
    await goto(name);
    await fit();
    await shot(key);
    if (name === "教室座位") {
      for (const w of [1440, 390]) {
        await size(w);
        await click("详情");
        await click("编辑教室", drawer);
        await fit();
        await shot("room-" + w);
        const title = editor.getByLabel("名称");
        const val = await title.inputValue();
        await title.fill("松木教室");
        await click("确认");
        await editor.locator("[role=alert]").waitFor();
        assert.equal(await title.inputValue(), "松木教室");
        await title.fill(val);
        await click("确认");
        await text("编辑教室成功");
        await loaded();
      }
      await size(1440);
    }
    if (name === "日报") {
      const event = p.waitForEvent("download");
      await click("导出 CSV");
      assert((await event).suggestedFilename().endsWith(".csv"));
    }
  }
  assert(
    await p.evaluate(async () => {
      await document.fonts.load("12px NextIcon");
      await document.fonts.load("12px WindIcon");
      return (
        [...document.fonts].filter((f) => f.status === "loaded").length >= 2
      );
    }),
  );
  await logout();
  await size(390);
  await login(true);
  for (const w of widths) {
    await size(w);
    await fit();
    await shot("student-" + w);
  }
  await size(390);
  await click("按教练", p.locator(".board"));
  await loaded();
  await shot("coaches");
  await click("查看课表", row("叶宁"));
  await loaded();
  assert((await list().allInnerTexts()).every((x) => x.includes("叶宁")));
  await click("按课程", p.locator(".board"));
  await loaded();
  await shot("courses");
  await p.getByLabel("关键词").fill("核心普拉提");
  await click("查询");
  await loaded();
  await click("查看课表");
  await loaded();
  await click("预约", row("08:00"));
  await editor.locator("button.primary:enabled").waitFor();
  await click("B2", editor);
  assert(await btn("A2", editor).isDisabled());
  await fit();
  await shot("seat-mobile");
  await size(1440);
  await shot("seat");
  await size(390);
  await click("确认");
  await text("预约成功");
  await loaded();
  await goto("预约记录");
  await shot("mine");
  await click("详情", row("B2"));
  await fit();
  await shot("receipt");
  await click("取消预约", drawer);
  await click("确认");
  await text("取消预约成功");
  await loaded();
  await goto("课程卡");
  await shot("card-mobile");
  await goto("站内通知");
  await shot("inbox");
  await goto("课程表");
  await p.getByLabel("关键词").fill("风庭单车房");
  await click("查询");
  await loaded();
  await click("加入候补", row("风庭单车房"));
  await shot("wait");
  await click("确认");
  await text("候补登记成功");
  await goto("预约记录");
  await click("取消预约", row("候补"));
  await click("确认");
  await text("取消预约成功");
  await logout();
  await size(1366);
  await login(false, true);
  await shot("coach");
  await click("详情", row("核心普拉提"));
  await click("签到二维码", drawer);
  await editor.locator("canvas").waitFor();
  assert(await editor.locator("canvas").evaluate((c) => c.width === 220));
  await click("关闭");
  await click("点名册", drawer);
  await loaded();
  await shot("attendance");
  await logout();
  await p.reload();
  await btn("登录").waitFor();
  assert.equal(await list().count(), 0);
  assert.deepEqual(errors, []);
  console.log(
    "Both roles fit",
    widths.join(","),
    "filters, pagination, drawer, duplicate, edit, 503 retry, CSV, fonts, dual entries, seat, wait, cancellations, coach attendance roster and logout passed",
  );
} catch (e) {
  console.error(
    e.message,
    errors,
    (await p.locator("body").innerText()).slice(0, 410),
  );
  await shot("failure");
  throw e;
} finally {
  await browser.close();
}
