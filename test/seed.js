import {
  client,
  password,
  room,
  course,
  day,
  checks,
  pause,
} from "./client.js";
const a = client();
await a.login();
for (const [i, label] of [
  "叶宁",
  "方可",
  "舒悦",
  "虞夏",
  "高远",
  "唐悦",
  "江晓",
  "周禾",
  "乔熙",
  "何莹",
  "吴阳",
  "徐舟",
].entries()) {
  const coach = i < 3;
  const { id } = await a.cmd("新建账号", {
    kind: coach ? "coach" : "student",
    label,
    login: (coach ? "coach" : "learner") + i,
    password,
    bio: coach
      ? [
          "关注动作控制与关节活动度",
          "从呼吸练习到全身舒展",
          "专项体能训练与运动恢复",
        ][i]
      : "",
  });
  if (!coach && i < 10)
    await a.cmd("发卡", {
      student: id,
      plan: "团课次卡",
      unit: "次",
      balance: 12,
      expires: day(90),
    });
}
for (const [i, title] of ["向阳教室", "松木教室", "风庭单车房"].entries())
  await a.cmd("新建教室", {
    ...room,
    title,
    color: ["#367869", "#98672e", "#276899"][i],
  });
for (const [i, title] of [
  "核心普拉提",
  "肩颈放松",
  "节奏单车",
  "晨间流瑜伽",
  "体能基础",
  "运动康复私教",
  "垫上拉伸",
  "基础力量",
  "呼吸练习",
].entries()) {
  const gate = [
    "指定卡",
    "持卡",
    "指定卡",
    "公开",
    "持卡",
    "授权",
    "公开",
    "持卡",
    "公开",
  ][i];
  await a.cmd("新建课程", {
    ...course,
    title,
    gate,
    bio: [
      "小班练习，侧重腹部与骨盆稳定",
      "舒缓久坐带来的肩背紧张",
      "结合节奏和阻力分段骑行",
      "从基础体式开始",
      "练习深蹲和髋关节发力",
      "单人动作评估",
      "请自备瑜伽垫",
      "自重训练",
      "静坐与腹式呼吸",
    ][i],
    mode: ["签到", "当天", "批量"][i % 3],
  });
  await pause(130);
}
for (let i = 0; i < 12; i++) {
  let { id } = await a.cmd("排课", {
    course: (i % 9) + 1,
    coach: (i % 3) + 2,
    room: (i % 3) + 1,
    starts:
      day(1 + Math.floor(i / 4)) +
      "T" +
      ["08:00", "10:00", "14:00", "18:30"][i % 4],
    duration: 60,
    capacity: i === 2 ? 3 : i === 5 ? 1 : 12,
    minimum: 1,
  });
  if (i !== 5)
    for (let j = 0; j < (i === 2 ? 4 : i === 0 ? 3 : 1); j++) {
      await a.cmd("预约", {
        id,
        student: 5 + j,
        seat: i === 0 ? ["A2", "B1", "B4"][j] : "",
      });
      await pause(165);
    }
}
console.log("Seed HTTP", checks);
