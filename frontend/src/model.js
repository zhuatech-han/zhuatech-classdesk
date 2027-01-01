export const sections = {
  rooms: ["教室座位", "新建教室", "title nr nc color", "编辑教室"],
};
export const labels = {
  title: "名称",
  nr: "行数",
  nc: "列数",
  color: "座位颜色",
  seats: "座位名（逗号分隔）",
  state: "状态",
};
export const forms = { 新建教室: ["title", "nr", "nc", "color", "seats"] };
export const defaults = {
  nr: 3,
  nc: 5,
  color: "#267c72",
  seats: "A1,A2,-,A3,A4,B1,B2,-,B3,B4,C1,C2,-,C3,C4",
};
export const types = { nr: "number", nc: "number", color: "color" };
Object.assign(sections, {
  lessons: [
    "课程表",
    "排课",
    "title starts coach_name room_name availability waiting mode",
  ],
  bookings: [
    "预约记录",
    "",
    "student_name title starts seat position_no payment",
  ],
  courses: ["按课程", "新建课程", "title bio mode plan cost"],
  coaches: ["按教练", "", "label bio"],
  accounts: [
    "学员与教练",
    "新建账号",
    "label login kind blocked_until created",
  ],
  cards: ["课程卡", "发卡", "student_name plan unit balance held expires"],
  ledger: [
    "扣退明细",
    "",
    "student_name booking plan unit delta balance created",
  ],
  notices: ["站内通知", "", "title starts body created"],
  permits: ["课程授权", "课程授权", "student_name login title", "撤销授权"],
  routines: [
    "固定约课",
    "每周固定",
    "student_name title coach_name weekday at_time",
    "停止固定",
  ],
  daily: [
    "日报",
    "",
    "period title coach_name sessions reserved attended missed charged teaching",
  ],
  monthly: [
    "月报",
    "",
    "period title coach_name sessions reserved attended missed charged teaching",
  ],
  audit: ["操作审计", "", "event actor target created"],
});
Object.assign(labels, {
  login: "账号",
  label: "姓名",
  kind: "角色",
  password: "密码",
  old: "当前密码",
  bio: "介绍",
  coach_bio: "教练介绍",
  student_name: "学员",
  coach_name: "教练",
  room_name: "教室",
  starts: "上课时间",
  ends: "结束时间",
  teacher_time: "教练签到",
  duration: "时长（分钟）",
  course: "课程",
  room: "教室",
  student: "学员",
  coach: "教练",
  capacity: "人数上限",
  minimum: "开课人数",
  availability: "余位 / 上限",
  waiting: "候补人数",
  gate: "预约资格",
  mode: "扣卡方式",
  cost: "单课用量（次或分）",
  days: "提前天数",
  cut: "提前停止预约（分钟）",
  cancel_min: "提前停止取消（分钟）",
  remind: "提前提醒（小时）",
  waitable: "满员候补",
  reason: "停课原因",
  plan: "卡种",
  balance: "余额",
  unit: "单位",
  expires: "有效期至",
  held: "占用",
  lesson: "课次",
  card: "课程卡",
  qty: "用量",
  paid: "扣卡状态",
  payment: "扣卡状态",
  position_no: "候补顺位",
  created: "登记时间",
  attended: "签到",
  note: "备注",
  feedback: "教练课评",
  review: "学员点评",
  body: "内容",
  seat: "座位",
  mine: "我的预约",
  booking: "预约号",
  delta: "变动",
  event: "操作",
  actor: "操作人",
  target: "对象",
  period: "周期",
  sessions: "课次",
  reserved: "正选",
  charged: "扣卡笔数",
  missed: "缺席",
  teaching: "教练出勤",
  blocked_until: "限约至",
  until: "限约至",
  at_time: "开课时间",
  weekday: "周几（1–7）",
  daily: "日上限",
  weekly: "自然周上限",
  upcoming: "未来七日上限",
  code: "签到码",
});
Object.assign(defaults, {
  days: 14,
  cut: 0,
  cancel_min: 60,
  remind: 24,
  waitable: 1,
  mode: "签到",
  cost: 1,
  gate: "指定卡",
  plan: "团课次卡",
  kind: "student",
  unit: "次",
  balance: 10,
  duration: 60,
  minimum: 1,
  capacity: 12,
});
for (const [key, str] of Object.entries({
  改密: "old password",
  新建账号: "kind label login password bio",
  重置密码: "password",
  新建课程: "title bio gate plan cost mode days cut cancel_min remind waitable",
  排课: "course coach room starts duration capacity minimum",
  预约: "student card note",
  发卡: "student plan unit balance expires",
  限约: "until",
  课程授权: "student course",
  每周固定: "student course coach weekday at_time",
  预约上限: "daily weekly upcoming",
  课评: "body",
  点评: "body",
  通知: "body",
  签到: "code",
}))
  forms[key] = str.split(" ");
Object.assign(types, {
  password: "password",
  old: "password",
  expires: "date",
  until: "date",
  starts: "datetime-local",
  at_time: "time",
});
for (const k of "days cut cancel_min remind cost duration minimum capacity balance daily weekly upcoming weekday".split(
  " ",
))
  types[k] = "number";
export const options = {
  kind: [
    ["student", "学员"],
    ["coach", "教练"],
  ],
  waitable: [
    [1, "允许"],
    [0, "关闭"],
  ],
  gate: ["指定卡", "持卡", "授权", "公开"],
  mode: ["当天", "签到", "批量"],
  unit: ["次", "年卡", "分"],
};
export const states = {
  lessons: ["开放", "暂停", "进行中", "已结束", "停课"],
  bookings: [
    "已预约",
    "候补",
    "已签到",
    "缺席",
    "已取消",
    "人数不足",
    "教务停课",
    "候补结束",
    "资格失效",
  ],
  accounts: ["正常", "已冻结"],
  ledger: ["扣卡", "退卡"],
  cards: ["有效", "过期", "已用尽"],
  audit: ["成功", "失败", "拒绝"],
};
export const left = (r) =>
  r.capacity - (r.occupied ? r.occupied.split(",").length : 0);
export function fmt(r, k) {
  if (k === "availability") return left(r) + " / " + r.capacity;
  if (k === "payment" || k === "paid")
    return !r.card
      ? "免扣"
      : r.paid
        ? "已扣"
        : ["已预约", "已签到", "候补"].includes(r.state) ||
            (r.state === "缺席" && r.mode === "批量")
          ? "待扣"
          : "未扣";
  if (k === "kind") return r.kind === "coach" ? "教练" : "学员";
  if (k === "waitable") return r.waitable ? "允许" : "关闭";
  if (k === "plan" && r.gate && r.gate !== "指定卡") return r.gate;
  const v = r[k];
  if (v === null || v === undefined || v === "") return "—";
  if (typeof v === "string" && /^\d{4}-\d\d-\d\d[T ]/.test(v))
    return v.slice(0, 16).replace("T", " ");
  return v;
}
