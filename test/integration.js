import {
  client,
  password,
  day,
  checks,
  pause,
  course,
  room,
} from "./client.js";
import assert from "node:assert/strict";
import { execFileSync } from "node:child_process";
const sql = (s) =>
  execFileSync(
    "docker",
    [
      "compose",
      "--env-file",
      process.env.CLASS_ENV,
      "exec",
      "-T",
      "mysql",
      "sh",
      "-ec",
      'MYSQL_PWD="$MYSQL_PASSWORD" mysql -N -B -uclassdesk zhuatech_classdesk',
    ],
    { input: s, encoding: "utf8" },
  ).trim();
assert.equal(
  sql("select count(*) from lesson"),
  "12",
  "Only run on a fresh seeded QA database",
);
const a = client(),
  b = client(),
  c = client(),
  d = client(),
  t = client(),
  guest = client();
await guest.list("lessons", {}, 401);
await a.login();
await a.call("command", { op: "执行检查" }, 403, false);
await t.login("coach0", password);
for (const [i, x] of [b, c, d, guest].entries())
  await x.login("learner" + [7, 8, 9, 10][i], password, "student");
for (const k of ["audit", "accounts", "rooms", "daily", "permits", "routines"])
  await b.list(k, {}, 403);
await b.cmd("发卡", {}, 403);
await b.cmd("预约", { id: 1, student: 5 }, 403);
await b.cmd("取消预约", { id: 1 }, 403);
await t.cmd("停课", { id: 2 }, 403);
await t.list("cards", {}, 403);
assert.equal((await t.list("lessons", { lesson: 2 })).total, 0);
assert.equal((await b.list("lessons")).rows[0].code, undefined);
await a.cmd(
  "新建教室",
  { ...room, title: "错误", seats: "A,A", nr: 1, nc: 2 },
  400,
);
await a.cmd("编辑教室", { ...room, title: "风庭单车房", id: 3, rev: 98 }, 409);
const plan = async (course, dayNo, extra = {}, status) =>
  a.cmd(
    "排课",
    {
      course,
      coach: 2,
      room: 1,
      starts: day(dayNo) + "T08:00",
      duration: 60,
      capacity: 1,
      minimum: 1,
      ...extra,
    },
    status,
  );
await plan(1, 1, {}, 409);
await plan(1, 5, { capacity: 13 }, 409);
await b.cmd("预约", { id: 1, seat: "-" }, 409);
await b.cmd("预约", { id: 1, card: 1 }, 409);
await guest.cmd("预约", { id: 1 }, 409);
await guest.cmd("预约", { id: 6 }, 409);
await a.cmd("课程授权", { course: 6, student: 12 });
await guest.cmd("预约", { id: 6 });
await a.cmd("发卡", {
  student: 12,
  plan: "私教",
  unit: "次",
  balance: 1,
  expires: day(10),
});
await guest.cmd("预约", { id: 1 }, 409);
await guest.cmd("预约", { id: 2 });
await guest.cmd("预约", { id: 5 }, 409);
await a.cmd("发卡", {
  student: 12,
  plan: "团课次卡",
  unit: "次",
  balance: 4,
  expires: day(0),
});
await guest.cmd("预约", { id: 1 }, 409);
await pause(1300);
const race = await Promise.all(
  [b, c, d].map((x) => x.cmd("预约", { id: 1, seat: "A1" }, [200, 409])),
);
assert.equal(race.filter((r) => r.http === 200).length, 1);
const idx = race.findIndex((r) => r.http === 200);
await [b, c, d][idx].cmd("预约", { id: 1, seat: "A3" }, 409);
await a.cmd("取消预约", { id: race[idx].id });
console.log(
  "Same seat: 1/3, duplicate, wrong card, expired, grant, held balance and ACL passed",
);
const { id } = await plan(2, 5);
const rec = async (k) => (await a.list("bookings", { lesson: k })).rows;
const bal = async (x) => (await x.list("cards")).rows[0];
const orig = await bal(b);
const primary = await b.cmd("预约", { id, seat: "B2" });
const first = await c.cmd("预约", { id });
const second = await d.cmd("预约", { id });
assert.deepEqual(
  (await rec(id)).map((r) => r.position_no),
  [null, 1, 2],
);
// Move only disposable test lessons to exercise business time without changing the host clock.
const move = (id, offset) =>
  sql(
    "update lesson set starts=date_add(utc_timestamp(),interval " +
      (480 + offset) +
      " minute),ends=date_add(utc_timestamp(),interval " +
      (540 + offset) +
      " minute) where id=" +
      Number(id),
  );
const tick = () => a.cmd("执行检查");
if (new Date(Date.now() + 28800000).toISOString().slice(11, 16) >= "23:54")
  await pause(370000);
move(id, 4);
await tick();
await tick();
assert.equal((await bal(b)).balance, orig.balance - 1);
await Promise.all(
  [1, 2, 3].map(() => b.cmd("取消预约", { id: primary.id }, [200, 409])),
);
assert.equal((await bal(b)).balance, orig.balance);
assert.deepEqual(
  (await rec(id)).map((r) => r.state),
  ["已取消", "已预约", "候补"],
);
assert.equal((await rec(id))[1].seat, "B2");
await c.cmd("取消预约", { id: first.id });
assert.equal((await rec(id))[2].state, "已预约");
await d.cmd("取消预约", { id: second.id });
assert.equal(
  sql("select count(*) from ledger where booking=" + primary.id),
  "2",
);
console.log(
  "Two FIFO promotions, auto debit, concurrent cancel and refund passed",
);
await pause(1000);
const batch = (await plan(3, 6, { capacity: 5 })).id;
const m = await b.cmd("预约", { id: batch });
await c.cmd("预约", { id: batch });
move(batch, 3);
await t.cmd("点名", { id: m.id });
await t.cmd("签到批扣", { id: batch });
assert.deepEqual(
  (await rec(batch)).map((r) => r.paid),
  [1, 0],
);
const results = await Promise.all(
  [1, 2, 3, 4].map(() => t.cmd("批量扣卡", { id: batch }, [200, 409])),
);
assert.equal(results.filter((v) => v.http === 200).length, 1);
assert.equal(
  sql(
    "select count(*) from ledger e join booking b on e.booking=b.id where b.lesson=" +
      batch,
  ),
  "2",
);
await t.cmd("扣卡", { id: m.id }, 409);
const signin = (await plan(1, 7, { capacity: 5 })).id;
const p = await d.cmd("预约", { id: signin });
move(signin, 2);
const code = (await t.list("lessons", { lesson: signin })).rows[0].code;
await d.cmd("签到", { id: p.id, code: "x" }, 403);
await t.cmd("教练签到", { id: signin });
await t.cmd("教练签到", { id: signin }, 409);
const double = await Promise.all([
  d.cmd("签到", { id: p.id, code }, [200, 409]),
  t.cmd("点名", { id: p.id }, [200, 409]),
]);
assert.equal(double.filter((v) => v.http === 200).length, 1);
assert.equal(sql("select count(*) from ledger where booking=" + p.id), "1");
await t.cmd("课评", { id: p.id, body: "下次练习注意肩部放松" });
await d.cmd("点评", { id: p.id, body: "节奏合适" });
assert.match(
  (await d.list("bookings", { lesson: signin })).rows[0].feedback,
  /肩部/,
);
await t.cmd("通知", { id: signin, body: "请带好水杯" });
assert.equal((await d.list("notices", { q: "水杯" })).total, 1);
console.log(
  "Batch 1/4, attendance race 1/2, single ledger, coach and student reviews passed",
);
await pause(1250);
const small = (await plan(2, 8, { capacity: 3, minimum: 2 })).id;
const prev = await bal(b);
await b.cmd("预约", { id: small });
move(small, 1);
await tick();
move(small, -1);
await tick();
await tick();
assert.equal((await rec(small))[0].state, "人数不足");
assert.equal((await bal(b)).balance, prev.balance);
assert.equal((await bal(b)).held, prev.held);
const closed = (
  await a.cmd("新建课程", { ...course, title: "器械小班", waitable: 0 })
).id;
const single = (await plan(closed, 9)).id;
await a.cmd("暂停", { id: single });
await b.cmd("预约", { id: single }, 409);
await a.cmd("重开", { id: single });
await b.cmd("预约", { id: single });
await d.cmd("预约", { id: single }, 409);
await a.cmd("停课", { id: single });
const fixed = (await plan(4, 10)).id;
await a.cmd("每周固定", {
  course: 4,
  coach: 2,
  student: 10,
  weekday: new Date(day(10)).getUTCDay() || 7,
  at_time: "08:00",
});
await tick();
await tick();
assert.equal((await rec(fixed)).length, 1);
await a.cmd("预约上限", { daily: 1, weekly: 10, upcoming: 8 });
await c.cmd(
  "预约",
  { id: (await plan(4, 10, { starts: day(10) + "T10:00" })).id },
  409,
);
await a.cmd("预约上限", { daily: 8, weekly: 28, upcoming: 28 });
await pause(900);
for (const [i, unit] of ["分", "年卡"].entries()) {
  const planName = "延展" + unit;
  const level = (
    await a.cmd("新建课程", {
      ...course,
      plan: planName,
      mode: "批量",
      cost: 300,
      title: "专项训练" + (i + 1),
    })
  ).id;
  const card = (
    await a.cmd("发卡", {
      student: 13,
      plan: planName,
      unit,
      balance: 650,
      expires: day(90),
    })
  ).id;
  const lesson = (await plan(level, 14 + i)).id;
  const book = (await a.cmd("预约", { id: lesson, student: 13, card })).id;
  move(lesson, 3);
  await a.cmd("扣卡", { id: book });
  assert.equal(
    sql("select balance from card where id=" + card),
    unit === "分" ? "350" : "0",
  );
  await a.cmd("取消预约", { id: book });
  assert.equal(
    sql("select balance from card where id=" + card),
    unit === "分" ? "650" : "0",
  );
}
await a.cmd("冻结", { id: 12 });
await guest.list("lessons", {}, 401);
for (const k of "daily monthly audit bookings routines permits courses rooms cards ledger".split(
  " ",
))
  assert((await a.list(k)).total > 0);
console.log(
  "Below minimum auto-stop/refund, stop/full, weekly, quota, freeze and reports passed. HTTP assertions:",
  checks,
);
