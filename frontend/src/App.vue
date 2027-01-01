<script setup>
import { ref, computed, nextTick, onMounted } from "vue";
import StatusText from "./StatusText.vue";
import RecordDrawer from "./RecordDrawer.vue";
import SeatMap from "./SeatMap.vue";
import {
  sections,
  options,
  states,
  left,
  labels,
  forms,
  types,
  defaults,
  fmt,
} from "./model.js";
import QRCode from "qrcode";
const student = location.pathname != "/admin.html",
  user = ref(),
  menu = ref(false),
  busy = ref(false),
  loading = ref(true),
  error = ref(""),
  message = ref(""),
  formError = ref(""),
  modal = ref(),
  op = ref(""),
  draft = ref({}),
  detail = ref(),
  data = ref({}),
  filters = ref({}),
  applied = ref({}),
  page = ref(1),
  kind = ref("rooms"),
  auth = ref({});
const nav = computed(() =>
    student
      ? [
          "lessons",
          "coaches",
          "courses",
          "bookings",
          "cards",
          "ledger",
          "notices",
        ]
      : admin.value
        ? [
            "lessons",
            "bookings",
            "courses",
            "coaches",
            "rooms",
            "accounts",
            "cards",
            "ledger",
            "permits",
            "routines",
            "daily",
            "monthly",
            "audit",
          ]
        : ["lessons", "bookings", "notices", "daily", "monthly"],
  ),
  config = computed(() => sections[kind.value]),
  columns = computed(() => config.value[2].split(" ")),
  admin = computed(() => user.value?.kind === "admin");
let generation = 0;
function clear() {
  generation++;
  seq++;
  sets.value = {};
  draft.value = {};
  user.value = null;
  auth.value = {};
  data.value = {};
  filters.value = {};
  applied.value = {};
  detail.value = null;
  modal.value?.close();
  op.value = "";
  message.value = "";
  menu.value = false;
  loading.value = false;
}
async function api(path, body) {
  const epoch = generation;
  const res = await fetch("/api/" + path, {
    method: body ? "POST" : "GET",
    headers: {
      "Content-Type": "application/json",
      "X-ClassDesk": "1",
      ...(user.value ? { "X-Account": user.value.login } : {}),
    },
    body: body ? JSON.stringify(body) : null,
    signal: AbortSignal.timeout(15000),
  }).catch(() => {
    throw Error("网络异常，请刷新核对后再操作");
  });
  const result = await res.json().catch(() => null);
  if (epoch !== generation) throw Error("账号已变更");
  if (res.status === 401 && user.value) {
    clear();
    error.value = "登录失效，请重新登录";
  }
  if (!res.ok || !result)
    throw Error(
      result?.message ||
        (res.status === 429 ? "请求频繁，请稍后重试" : "请求失败，请刷新核对"),
    );
  return result;
}
let seq = 0;
async function load(p = 1) {
  const current = ++seq;
  loading.value = true;
  error.value = "";
  try {
    let result = await api(
      "page?" +
        new URLSearchParams({ kind: kind.value, page: p, ...applied.value }),
    );
    if (current === seq) {
      data.value = result;
      page.value = p;
    }
  } catch (e) {
    if (current === seq) error.value = e.message;
  } finally {
    if (current === seq) loading.value = false;
  }
}
function search() {
  message.value = "";
  applied.value = { ...filters.value };
  load();
}
function go(k, query = {}) {
  detail.value = null;
  data.value = {};
  kind.value = k;
  menu.value = false;
  filters.value = { ...(states[k] ? { state: "" } : {}), ...query };
  page.value = 1;
  search();
  window.scrollTo(0, 0);
}
async function login(restore = false) {
  busy.value = true;
  error.value = "";
  try {
    const who = restore
      ? (await api("session")).user
      : await api("login", {
          ...auth.value,
          mode: student ? "student" : "staff",
        });
    if (student !== (who.kind === "student")) throw Error("请切换登录入口");
    user.value = who;
    auth.value = {};
    if (student && scan.has("lesson"))
      go("bookings", { lesson: scan.get("lesson") });
    else go(nav.value[0]);
  } catch (e) {
    loading.value = false;
    if (!restore || e.message !== "登录已失效") error.value = e.message;
  } finally {
    busy.value = false;
  }
}
async function logout() {
  try {
    await api("logout", {});
    clear();
    error.value = "";
  } catch (e) {
    error.value = e.message;
  }
}
onMounted(() => login(true));
const sets = ref({}),
  qr = ref(),
  picking = ref(false),
  exporting = ref(false);
const fields = computed(() =>
  (forms[op.value.replace("编辑", "新建")] || []).filter((k) => {
    const d = draft.value;
    if (k === "student" && student) return false;
    if (k === "plan" && d.gate !== "指定卡" && op.value !== "发卡")
      return false;
    if (k === "cost" && !["持卡", "指定卡"].includes(d.gate)) return false;
    if ((k === "balance" && d.unit === "年卡") || (k === "card" && !d.cost))
      return false;
    return true;
  }),
);
const hints = {
  停课: "停止本节课程，取消全部预约及候补并退回扣次",
  取消预约: "取消该记录并释放占用，正选空位将按序递补",
  冻结: "该账号将被强制退出，已有预约继续有效",
  批量扣卡: "扣除全部正选学员尚未结算的卡次，包含缺席学员",
  签到批扣: "仅扣除已签到且未结算的卡次",
  删除点评: "删除本次学员点评",
  暂停: "停止接受新预约，已有预约不受影响",
  执行检查: "立即核对全部课次的开课人数、提醒与卡次",
};
const scan = new URLSearchParams(location.hash.slice(1));
const slot = (r) => String(r.starts).replace(" ", "T");
function status(r) {
  if (kind.value !== "lessons" || r.state !== "开放") return r.state;
  if (r.mine) return r.mine;
  return left(r) > 0 ? r.state : r.waitable ? "可候补" : "已满员";
}
function actions(r) {
  const own = student,
    k = kind.value,
    list = [];
  if (k === "courses" || k === "coaches")
    return [
      "查看课表",
      ...(admin.value && k === "courses" ? ["编辑课程"] : []),
    ];
  if (k === "accounts")
    return [
      r.state === "正常" ? "冻结" : "解冻",
      "重置密码",
      ...(r.kind === "student" ? ["限约"] : []),
    ];
  if (k === "lessons") {
    const minutes =
        (Date.parse(slot(r) + "Z") - Date.parse(data.value.clock + "Z")) /
        60000,
      future = minutes > 0,
      today = slot(r).slice(0, 10) === data.value.clock.slice(0, 10);
    if (
      r.state === "开放" &&
      minutes > r.cut &&
      minutes <= r.days * 1440 + 1440 &&
      (own ? !r.mine : admin.value) &&
      (left(r) > 0 || r.waitable)
    )
      list.push(left(r) > 0 ? "预约" : "加入候补");
    if (own) return list;
    list.push("点名册");
    if (r.state !== "停课") {
      if (today && !r.teacher_time) list.push("教练签到");
      if (today) list.push("签到二维码");
      if (r.mode === "批量" && (!future || today))
        list.push("签到批扣", "批量扣卡");
      if (future) list.push(r.state === "开放" ? "暂停" : "重开", "停课");
      list.push("通知");
    }
    return list;
  }
  if (k === "bookings") {
    const today = slot(r).slice(0, 10) === data.value.clock.slice(0, 10);
    if (r.state === "已预约" && today) list.push(own ? "签到" : "点名");
    if (
      !own &&
      r.mode === "批量" &&
      r.card &&
      !r.paid &&
      (today || slot(r) < data.value.clock) &&
      ["已签到", "已预约", "缺席"].includes(r.state)
    )
      list.push("扣卡");
    if (r.state === "已签到") list.push(own ? "点评" : "课评");
    if (admin.value && r.review) list.push("删除点评");
    if (["已预约", "候补"].includes(r.state) && slot(r) > data.value.clock)
      list.push("取消预约");
    return list;
  }
  return config.value[3] ? [config.value[3]] : [];
}
async function all(k, query = {}) {
  let rows = [],
    page = 1;
  for (;;) {
    const result = await api(
      "page?" + new URLSearchParams({ kind: k, ...query, page: page++ }),
    );
    rows.push(...result.rows);
    if (!result.rows.length || rows.length >= result.total) return rows;
  }
}
async function download() {
  exporting.value = true;
  try {
    const cols = [...columns.value, "state"];
    const rows = await all(kind.value, applied.value);
    const csv = [
      cols.map((k) => labels[k]),
      ...rows.map((r) => cols.map((k) => fmt(r, k))),
    ]
      .map((line) =>
        line
          .map(
            (v) =>
              '"' +
              String(v)
                .replace(/^([=+@-])/, "'$1")
                .replaceAll('"', '""') +
              '"',
          )
          .join(","),
      )
      .join("\r\n");
    const a = document.createElement("a");
    a.href = URL.createObjectURL(
      new Blob(["\ufeff", csv], { type: "text/csv;charset=utf-8" }),
    );
    a.download = config.value[0] + ".csv";
    a.click();
    setTimeout(() => URL.revokeObjectURL(a.href), 5000);
  } catch (e) {
    error.value = e.message;
  } finally {
    exporting.value = false;
  }
}
function view(r) {
  detail.value = r;
}
const lookup = {
  course: "courses",
  room: "rooms",
  student: "accounts",
  coach: "coaches",
  card: "cards",
};
async function edit(name, r = {}) {
  if (name === "查看课表")
    return go("lessons", {
      [kind.value === "coaches" ? "coach" : "course"]: r.id,
    });
  if (name === "点名册") return go("bookings", { lesson: r.id });
  formError.value = "";
  op.value = name === "加入候补" ? "预约" : name;
  draft.value = {
    ...defaults,
    ...r,
    body: name === "点评" ? r.review : name === "课评" ? r.feedback : "",
    code:
      name === "签到" && String(r.lesson) === scan.get("lesson")
        ? scan.get("code") || ""
        : "",
  };
  sets.value = { ...options };
  picking.value = true;
  await nextTick();
  modal.value.showModal();
  try {
    if (name === "签到二维码") {
      await QRCode.toCanvas(
        qr.value,
        location.origin + "/#lesson=" + r.id + "&code=" + r.code,
        { width: 220 },
      );
    }
    for (const k of fields.value.filter((k) => lookup[k])) {
      const rows = await all(lookup[k]);
      sets.value[k] = rows
        .filter(
          (a) =>
            k !== "student" || (a.kind === "student" && a.state === "正常"),
        )
        .map((a) => [
          a.id,
          k === "card"
            ? a.student_name +
              " · " +
              a.plan +
              " #" +
              a.id +
              " · 可用 " +
              (a.balance - a.held) +
              a.unit
            : a.title || a.label + (a.login ? " · " + a.login : ""),
        ]);
    }
  } catch (e) {
    formError.value = e.message;
  } finally {
    picking.value = false;
  }
}
async function save() {
  if (busy.value || picking.value || op.value === "签到二维码") return;
  busy.value = true;
  formError.value = "";
  try {
    const d = draft.value;
    await api("command", {
      op: op.value,
      ...(op.value === "预约" ? { seat: d.seat } : {}),
      ...(d.id ? { id: d.id, rev: d.rev } : {}),
      ...Object.fromEntries(fields.value.map((k) => [k, d[k]])),
    });
    modal.value.close();
    detail.value = null;
    message.value =
      (op.value === "预约" && left(d) === 0 ? "候补登记" : op.value) + "成功";
    if (op.value === "改密") {
      clear();
      return;
    }
    await load(page.value);
  } catch (e) {
    formError.value = e.message;
  } finally {
    busy.value = false;
  }
}
</script>
<template>
  <header class="topbar">
    <button
      v-if="user"
      class="menu-toggle link"
      aria-label="菜单"
      @click="menu = !menu"
    >
      <i class="next-icon next-icon-menu next-medium"></i>
    </button>
    <a
      class="brand"
      href="https://www.zhuatech.cn/"
      target="_blank"
      rel="noopener"
      >知华科技<span>课程预约系统</span></a
    >
    <div class="spacer"></div>
    <template v-if="user"
      ><small>{{ user.label }}</small
      ><button class="link" @click="edit('改密')">改密</button
      ><button class="link" @click="logout">退出</button></template
    >
  </header>
  <div v-if="!user" class="login-page">
    <form class="login-content" @submit.prevent="login()">
      <h1>{{ student ? "学员约课" : "教务与教练登录" }}</h1>
      <label
        >账号<input v-model="auth.login" autocomplete="username" required
      /></label>
      <label
        >密码<input
          v-model="auth.password"
          type="password"
          autocomplete="current-password"
          required
      /></label>
      <p v-if="error" role="alert">{{ error }}</p>
      <button class="primary" :disabled="busy">登录</button>
      <a :href="student ? '/admin.html' : '/'">{{
        student ? "教务与教练登录" : "学员登录"
      }}</a>
    </form>
  </div>
  <template v-else>
    <div v-if="menu" class="shade" @click="menu = false"></div>
    <nav class="sidebar" :class="{ open: menu }">
      <h2>{{ student ? "学员中心" : admin ? "课程管理" : "教练工作台" }}</h2>
      <button
        v-for="k in nav"
        :key="k"
        :class="{ active: k === kind }"
        @click="go(k)"
      >
        {{ sections[k][0] }}
      </button>
    </nav>
    <main class="workspace">
      <div class="breadcrumb">
        <button class="link" @click="go(nav[0])">
          {{ student ? "学员中心" : "工作台" }}
        </button>
        / {{ config[0] }}
      </div>
      <div class="heading">
        <h1>{{ config[0] }}</h1>
        <button
          v-if="admin && config[1]"
          class="primary"
          @click="edit(config[1])"
        >
          {{ config[1] }}
        </button>
      </div>
      <div v-if="student && kind === 'lessons'" class="board">
        <button @click="go('coaches')">按教练</button
        ><button @click="go('courses')">按课程</button>
      </div>
      <div v-if="kind === 'accounts' && data.policy" class="board">
        <button @click="edit('预约上限', data.policy)">预约上限</button>每日
        {{ data.policy.daily }} · 每周 {{ data.policy.weekly }} · 未来七日
        {{ data.policy.upcoming }}
      </div>
      <form class="filters" @submit.prevent="search">
        <input
          v-model="filters.q"
          aria-label="关键词"
          placeholder="输入关键词"
        />
        <select v-if="states[kind]" v-model="filters.state" aria-label="状态">
          <option value="">全部状态</option>
          <option v-for="a in states[kind]" :key="a">{{ a }}</option>
        </select>
        <input
          v-if="
            [
              'lessons',
              'bookings',
              'ledger',
              'notices',
              'audit',
              'accounts',
            ].includes(kind)
          "
          v-model="filters.date"
          type="date"
          aria-label="日期"
        />
        <button class="primary">查询</button
        ><button type="button" @click="go(kind)">重置</button
        ><span class="spacer"></span
        ><button
          v-if="
            !student &&
            ['daily', 'monthly', 'bookings', 'ledger'].includes(kind)
          "
          :disabled="exporting || loading || !data.total"
          type="button"
          @click="download"
        >
          导出 CSV</button
        ><button
          v-if="admin && kind === 'lessons'"
          type="button"
          @click="edit('执行检查')"
        >
          执行检查
        </button>
      </form>
      <p v-if="message" role="status">{{ message }}</p>
      <div v-if="error" role="alert">
        {{ error }}　<button @click="load(page)">重试</button>
      </div>
      <div v-else class="results">
        <div v-if="loading" class="loading">正在加载…</div>
        <p v-else-if="!data.total" class="empty">
          暂无匹配记录　<button class="link" @click="go(kind)">重置条件</button>
        </p>
        <template v-else>
          <div class="desktop-record-table">
            <table>
              <thead>
                <tr>
                  <th v-for="k in columns" :key="k">{{ labels[k] }}</th>
                  <th>状态</th>
                  <th>操作</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="r in data.rows" :key="r.id">
                  <td v-for="(k, i) in columns" :key="k">
                    <template v-if="!i"
                      ><button class="link name" @click="view(r)">
                        {{ fmt(r, k) }}</button
                      ><span class="code-line">#{{ r.id }}</span></template
                    ><template v-else>{{ fmt(r, k) }}</template>
                  </td>
                  <td><StatusText :text="status(r)" /></td>
                  <td>
                    <div class="row-actions">
                      <button class="link" @click="view(r)">详情</button
                      ><button
                        v-for="a in actions(r).slice(0, 1)"
                        :key="a"
                        class="link"
                        @click="edit(a, r)"
                      >
                        {{ a }}
                      </button>
                    </div>
                  </td>
                </tr>
              </tbody>
            </table>
          </div>
          <div class="mobile-record-list">
            <article v-for="r in data.rows" :key="r.id">
              <div class="mobile-record-heading">
                <button class="link name" @click="view(r)">
                  {{ fmt(r, columns[0]) }}</button
                ><StatusText :text="status(r)" />
              </div>
              <p class="summary">
                <span v-for="k in columns.slice(1)" :key="k"
                  >{{ labels[k] }} {{ fmt(r, k) }}</span
                >
              </p>
              <div class="row-actions">
                <button class="link" @click="view(r)">详情</button
                ><button
                  v-for="a in actions(r).slice(0, 1)"
                  :key="a"
                  class="link"
                  @click="edit(a, r)"
                >
                  {{ a }}
                </button>
              </div>
            </article>
          </div>
          <div class="pager">
            共 {{ data.total }} 条<button
              :disabled="page <= 1"
              @click="load(page - 1)"
            >
              上一页</button
            >{{ page }} / {{ Math.ceil(data.total / 8)
            }}<button
              :disabled="page * 8 >= data.total"
              @click="load(page + 1)"
            >
              下一页
            </button>
          </div>
        </template>
      </div>
      <footer class="app-footer">
        上海如静知华信息科技有限公司　<a href="https://www.zhuatech.cn/"
          >知华科技</a
        >
      </footer>
    </main>
    <RecordDrawer
      v-if="detail"
      :title="String(fmt(detail, columns[0]))"
      @close="detail = null"
    >
      <div class="detail-context">
        #{{ detail.id }}<StatusText :text="status(detail)" />
      </div>
      <div class="action-bar">
        <button
          v-for="(a, i) in actions(detail)"
          :key="a"
          :class="{ primary: i === 0 }"
          @click="edit(a, detail)"
        >
          {{ a }}
        </button>
      </div>
      <SeatMap v-if="detail.seats" :room="detail" />
      <div class="details-grid">
        <template
          v-for="k in Object.keys(detail).filter(
            (k) =>
              labels[k] && !['seats', 'code', 'course', 'coach'].includes(k),
          )"
          :key="k"
          ><div class="muted">{{ labels[k] }}</div>
          <div>{{ fmt(detail, k) }}</div></template
        >
      </div>
    </RecordDrawer>
    <dialog
      ref="modal"
      class="editor"
      @cancel="busy && $event.preventDefault()"
    >
      <form @submit.prevent="save">
        <h2>{{ op }}</h2>
        <div class="editor-body">
          <p v-if="draft.id" class="context">
            {{ draft.title || draft.label || draft.student_name }} #{{
              draft.id
            }}　{{ draft.starts ? fmt(draft, "starts") : "" }}　{{
              draft.student_name
            }}
          </p>
          <p v-if="hints[op]" class="context">{{ hints[op] }}</p>
          <template v-if="op === '预约'"
            ><p class="context">
              {{ left(draft) > 0 ? "选座" : "满员，加入候补" }} ·
              {{ draft.gate }} {{ draft.plan }} ·
              {{
                draft.cost
                  ? draft.mode + "扣卡，单课用量 " + draft.cost
                  : "免扣"
              }}
            </p>
            <SeatMap
              v-if="left(draft) > 0"
              v-model="draft.seat"
              :room="draft"
              selectable
          /></template>
          <canvas v-if="op === '签到二维码'" ref="qr" class="qr"></canvas>
          <label v-for="k in fields" :key="k"
            ><span>{{ labels[k] }}</span>
            <select
              v-if="sets[k] || lookup[k]"
              v-model="draft[k]"
              :required="k !== 'card'"
            >
              <option :value="undefined">
                {{ k === "card" ? "自动匹配" : "请选择" }}
              </option>
              <option
                v-for="item in sets[k]"
                :key="Array.isArray(item) ? item[0] : item"
                :value="Array.isArray(item) ? item[0] : item"
              >
                {{ Array.isArray(item) ? item[1] : item }}
              </option>
            </select>
            <input
              v-else
              v-model="draft[k]"
              :type="types[k] || 'text'"
              :required="!['bio', 'note'].includes(k)"
              :autocomplete="types[k] === 'password' ? 'new-password' : 'off'"
          /></label>
          <SeatMap v-if="fields.includes('seats')" :room="draft" />
        </div>
        <p v-if="formError" role="alert">{{ formError }}</p>
        <div class="bar">
          <button type="button" :disabled="busy" @click="modal.close()">
            关闭</button
          ><button
            v-if="op !== '签到二维码'"
            class="primary"
            :disabled="busy || picking"
          >
            确认
          </button>
        </div>
      </form>
    </dialog>
  </template>
</template>
