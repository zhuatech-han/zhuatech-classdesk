import { parseEnv } from "node:util";
import { readFileSync } from "node:fs";
import assert from "node:assert/strict";
import { randomBytes } from "node:crypto";
const file = process.env.CLASS_ENV;
assert(file && file !== ".env", "Specify the disposable CLASS_ENV");
export const env = parseEnv(readFileSync(file, "utf8"));
export const base = "http://127.0.0.1:" + Number(env.WEB_PORT);
export const secret = () => randomBytes(18).toString("hex");
export let checks = 0;
export function client() {
  let cookie = "";
  const call = async (path, data, expected = 200, header = true) => {
    const res = await fetch(base + "/api/" + path, {
      headers: {
        cookie,
        "Content-Type": "application/json",
        ...(header ? { "X-ClassDesk": "1" } : {}),
      },
      method: data ? "POST" : "GET",
      body: data ? JSON.stringify(data) : null,
    });
    const body = await res.json().catch(() => ({}));
    assert(
      [expected].flat().includes(res.status),
      path + " " + data?.op + " " + (body.message || res.status),
    );
    checks++;
    if (res.headers.has("set-cookie"))
      cookie = res.headers.get("set-cookie").split(";")[0];
    return { ...body, http: res.status };
  };
  return {
    call,
    login: (
      login = "admin",
      password = env.ADMIN_PASSWORD,
      mode = "staff",
      status,
    ) => call("login", { login, password, mode }, status),
    cmd: (op, rest = {}, status) => call("command", { op, ...rest }, status),
    list: (kind, params = {}, status) =>
      call("page?" + new URLSearchParams({ kind, ...params }), null, status),
  };
}
export const pause = (ms = 500) => new Promise((ok) => setTimeout(ok, ms));
export const day = (offset = 0) =>
  new Date(Date.now() + 8 * 3600000 + offset * 86400000)
    .toISOString()
    .slice(0, 10);
export const password = env.ADMIN_PASSWORD.slice(0, 26);
export const room = {
  nr: 3,
  nc: 5,
  color: "#357966",
  seats: "A1,A2,-,A3,A4,B1,B2,-,B3,B4,C1,C2,-,C3,C4",
};
export const course = {
  gate: "指定卡",
  plan: "团课次卡",
  mode: "签到",
  cost: 1,
  days: 30,
  cut: 0,
  cancel_min: 0,
  remind: 24,
  waitable: 1,
};
