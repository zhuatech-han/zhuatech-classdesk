package cn.zhuatech.classdesk;

import static cn.zhuatech.classdesk.Rules.*;

import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class Book {
  final JdbcTemplate db;
  final BCryptPasswordEncoder encoder;

  Book(JdbcTemplate db, BCryptPasswordEncoder encoder) {
    this.db = db;
    this.encoder = encoder;
  }

  void audit(String who, String event, String target, String result) {
    db.update(
        "insert into audit(actor,event,target,result,created) values(?,?,?,?,?)",
        who,
        event,
        target,
        result,
        now());
  }

  static long num(Map<String, Object> row, String key) {
    return ((Number) row.get(key)).longValue();
  }

  static Map<String, Object> one(List<Map<String, Object>> rows) {
    if (rows.isEmpty()) throw new Problem(404, "记录不存在");
    return rows.getFirst();
  }

  User active(User u, boolean lock) {
    if (u == null
        || db.queryForList(
                "select id from account where id=? and revision=? and enabled=1"
                    + (lock ? " for share" : ""),
                u.id(),
                u.revision())
            .isEmpty()) throw new Problem(401, "登录已失效");
    return u;
  }

  static int n(Map<String, Object> r, String k) {
    return ((Number) r.get(k)).intValue();
  }

  static String s(Map<String, Object> r, String k) {
    return Objects.toString(r.get(k), "");
  }

  static LocalDateTime time(Map<String, Object> r, String k) {
    return LocalDateTime.parse(s(r, k).replace(" ", "T"));
  }

  static int integer(Map<String, String> d, String k, int lo, int hi) {
    String v = field(d, k, 9);
    if (v.matches("[0-9]+")) {
      int x = Integer.parseInt(v);
      if (x >= lo && x <= hi) return x;
    }
    throw new Problem(k + " 允许范围 " + lo + "–" + hi);
  }

  static String choice(Map<String, String> d, String k, String opts) {
    String v = field(d, k, 36);
    if (!List.of(opts.split("/")).contains(v)) throw new Problem("选项无效");
    return v;
  }

  static String optional(Map<String, String> d, String k, int len) {
    return Objects.toString(d.get(k), "").isBlank() ? "" : field(d, k, len);
  }

  static void ensure(boolean b, String msg) {
    if (!b) throw new Problem(409, msg);
  }

  int count(String sql, Object... args) {
    return db.queryForObject(sql, Integer.class, args);
  }

  Map<String, Object> get(String sql, Object... args) {
    return one(db.queryForList(sql, args));
  }

  int last() {
    return count("select last_insert_id()");
  }

  static final String LESSON =
      "select l.*,c.title,c.gate,c.plan,c.mode,c.cost,c.days,c.cut,c.cancel_min,c.waitable,c.remind,r.seats from lesson l join course c on c.id=l.course join room r on r.id=l.room ";

  Map<String, Object> lesson(int id) {
    return get(LESSON + "where l.id=?", id);
  }

  void staff(User u, Map<String, Object> l) {
    u.require(u.admin() || u.kind().equals("coach") && u.id() == n(l, "coach"));
  }

  void notify(int student, int lesson, String msg) {
    db.update(
        "insert into notice(recipient,lesson,body,created) values(?,?,?,?)",
        student,
        lesson,
        msg,
        now());
  }

  void checkStudent(int st) {
    ensure(
        count(
                "select count(*) from account where id=? and enabled=1 and kind='student' and (blocked_until is null or blocked_until<?)",
                st,
                now().toLocalDate())
            == 1,
        "学员账号不可约课");
  }

  static List<String> seats(String v, int rows, int cols) {
    var list = List.of(v.split(",", -1));
    var seen = new HashSet<String>();
    if (rows * cols != list.size()) throw new Problem("座位数须等于行数乘列数，用半角逗号分隔，过道填 -");
    for (String a : list)
      if (!a.equals("-")
          && (!a.matches("[一-龥a-zA-Z0-9_]{1,8}") || !seen.add(a.toLowerCase(Locale.ROOT))))
        throw new Problem("座位名不能重复，限 1–8 位中英文、数字或下划线");
    if (seen.isEmpty()) throw new Problem("至少保留一个座位");
    return list;
  }

  // 单店内修改和时钟任务按同一行锁串行化，避免多课共同透支。
  void lock() {
    get("select id from policy where id=1 for update");
  }

  @Transactional
  public Object command(User u, Map<String, String> d) {
    lock();
    active(u, false);
    String op = field(d, "op", 16);
    int key = d.containsKey("id") ? id(d, "id") : 0;
    try {
      switch (op) {
        case "改密" -> {
          ensure(
              encoder.matches(
                  field(d, "old", 72),
                  s(get("select passhash from account where id=?", u.id()), "passhash")),
              "原密码错误");
          db.update(
              "update account set passhash=?,revision=revision+1 where id=?",
              encoder.encode(password(field(d, "password", 72))),
              u.id());
          key = u.id();
        }
        case "新建账号" -> {
          u.require(u.admin());
          String login = field(d, "login", 32);
          if (!login.matches("[a-z][a-z0-9_]{2,31}"))
            throw new Problem("账号须为小写字母开头的 3–32 位小写字母、数字或下划线");
          db.update(
              "insert into account(login,label,kind,passhash,bio,created) values(?,?,?,?,?,?)",
              login,
              field(d, "label", 36),
              choice(d, "kind", "coach/student"),
              encoder.encode(password(field(d, "password", 72))),
              optional(d, "bio", 240),
              now());
          key = last();
        }
        case "冻结", "解冻", "重置密码", "限约" -> {
          u.require(u.admin());
          get("select id from account where kind<>'admin' and id=?", key);
          if (op.equals("重置密码"))
            db.update(
                "update account set passhash=?,revision=revision+1 where id=?",
                encoder.encode(password(field(d, "password", 72))),
                key);
          else if (op.equals("限约"))
            db.update(
                "update account set blocked_until=? where id=? and kind='student'",
                LocalDate.parse(field(d, "until", 10)),
                key);
          else
            db.update(
                "update account set enabled=?,revision=revision+1 where id=?",
                op.equals("解冻") ? 1 : 0,
                key);
        }
        case "预约上限" -> {
          u.require(u.admin());
          db.update(
              "update policy set daily=?,weekly=?,upcoming=? where id=1",
              integer(d, "daily", 1, 100),
              integer(d, "weekly", 1, 700),
              integer(d, "upcoming", 1, 700));
          key = 1;
        }
        case "新建教室", "编辑教室" -> {
          u.require(u.admin());
          int nr = integer(d, "nr", 1, 16), nc = integer(d, "nc", 1, 12);
          String layout = field(d, "seats", 1800),
              color = field(d, "color", 7),
              name = field(d, "title", 40);
          seats(layout, nr, nc);
          if (!color.matches("#[0-9A-Fa-f]{6}")) throw new Problem("教室颜色无效");
          if (op.equals("新建教室")) {
            db.update(
                "insert into room(title,nr,nc,seats,color) values(?,?,?,?,?)",
                name,
                nr,
                nc,
                layout,
                color);
            key = last();
          } else {
            ensure(
                count("select count(*) from lesson where room=?", key) == 0
                    || s(
                            get("select seats from room where id=? and nr=? and nc=?", key, nr, nc),
                            "seats")
                        .equals(layout),
                "已排课教室请新增布局");
            ensure(
                db.update(
                        "update room set title=?,nr=?,nc=?,seats=?,color=?,rev=rev+1 where id=? and rev=?",
                        name,
                        nr,
                        nc,
                        layout,
                        color,
                        key,
                        id(d, "rev"))
                    == 1,
                "记录已变更，请刷新");
          }
        }
        case "新建课程", "编辑课程" -> {
          u.require(u.admin());
          String gate = choice(d, "gate", "公开/持卡/指定卡/授权"), mode = choice(d, "mode", "当天/签到/批量");
          var args =
              new ArrayList<Object>(
                  List.of(
                      field(d, "title", 40),
                      optional(d, "bio", 240),
                      gate,
                      gate.equals("指定卡") ? field(d, "plan", 36) : "",
                      mode,
                      gate.equals("公开") || gate.equals("授权") ? 0 : integer(d, "cost", 1, 999999),
                      integer(d, "days", 1, 180),
                      integer(d, "cut", 0, 1440),
                      integer(d, "cancel_min", 0, 1440),
                      integer(d, "remind", 0, 48),
                      integer(d, "waitable", 0, 1)));
          String fields =
              "title=?,bio=?,gate=?,plan=?,mode=?,cost=?,days=?,cut=?,cancel_min=?,remind=?,waitable=?";
          if (op.equals("新建课程")) {
            db.update("insert into course set " + fields, args.toArray());
            key = last();
          } else {
            ensure(count("select count(*) from lesson where course=?", key) == 0, "已排课，规则变更请新建课程");
            args.add(key);
            args.add(id(d, "rev"));
            ensure(
                db.update(
                        "update course set " + fields + ",rev=rev+1 where id=? and rev=?",
                        args.toArray())
                    == 1,
                "版本冲突");
          }
        }
        case "发卡" -> {
          u.require(u.admin());
          int st = id(d, "student");
          checkStudent(st);
          String unit = choice(d, "unit", "次/分/年卡");
          LocalDate end = LocalDate.parse(field(d, "expires", 10));
          ensure(!end.isBefore(now().toLocalDate()), "有效期已过");
          db.update(
              "insert into card(student,plan,unit,balance,expires) values(?,?,?,?,?)",
              st,
              field(d, "plan", 36),
              unit,
              unit.equals("年卡") ? 0 : integer(d, "balance", 1, 999999999),
              end);
          key = last();
        }
        case "课程授权", "每周固定" -> {
          u.require(u.admin());
          int st = id(d, "student");
          checkStudent(st);
          int course = id(d, "course");
          if (op.equals("课程授权"))
            db.update("insert into permit(student,course) values(?,?)", st, course);
          else {
            int coach = id(d, "coach");
            get("select id from account where id=? and kind='coach'", coach);
            db.update(
                "insert into routine(student,course,coach,weekday,at_time) values(?,?,?,?,?)",
                st,
                course,
                coach,
                integer(d, "weekday", 1, 7),
                LocalTime.parse(field(d, "at_time", 5)).toString());
          }
          key = last();
        }
        case "撤销授权", "停止固定" -> {
          u.require(u.admin());
          ensure(
              db.update(
                      "delete from " + (op.equals("撤销授权") ? "permit" : "routine") + " where id=?",
                      key)
                  == 1,
              "记录已撤销");
        }
        case "排课" -> {
          u.require(u.admin());
          int c = id(d, "course"), r = id(d, "room"), t = id(d, "coach");
          get("select id from course where id=?", c);
          get("select id from account where id=? and kind='coach' and enabled=1", t);
          var start = LocalDateTime.parse(field(d, "starts", 16));
          var end = start.plusMinutes(integer(d, "duration", 5, 720));
          ensure(start.isAfter(now()) && start.getYear() <= 9998, "请选择未来的开课时间");
          int cap = integer(d, "capacity", 1, 192);
          ensure(
              Arrays.stream(s(get("select seats from room where id=?", r), "seats").split(","))
                      .filter(x -> !x.equals("-"))
                      .count()
                  >= cap,
              "人数上限超过座位数");
          ensure(
              count(
                      "select count(*) from lesson where (room=? or coach=?) and starts<? and ends>? and phase<>'停课'",
                      r,
                      t,
                      end,
                      start)
                  == 0,
              "教室或教练时段冲突");
          db.update(
              "insert into lesson(course,coach,room,starts,ends,capacity,minimum,code) values(?,?,?,?,?,?,?,?)",
              c,
              t,
              r,
              start,
              end,
              cap,
              integer(d, "minimum", 1, cap),
              UUID.randomUUID().toString());
          key = last();
        }
        case "预约" -> {
          int st = u.student() ? u.id() : id(d, "student");
          u.require(
              u.admin() || u.student() && (!d.containsKey("student") || st == id(d, "student")));
          key =
              reserve(
                  lesson(key),
                  st,
                  optional(d, "seat", 16),
                  d.containsKey("card") && !optional(d, "card", 9).isEmpty() ? id(d, "card") : 0,
                  optional(d, "note", 100));
        }
        case "暂停", "重开", "停课", "教练签到", "通知", "批量扣卡", "签到批扣" -> {
          var l = lesson(key);
          staff(u, l);
          var start = time(l, "starts");
          ensure(!s(l, "phase").equals("停课"), "本节已停课");
          switch (op) {
            case "暂停", "重开" -> {
              ensure(start.isAfter(now()), "已开课");
              db.update("update lesson set phase=? where id=?", op.equals("暂停") ? "暂停" : "开放", key);
            }
            case "停课" -> {
              ensure(start.isAfter(now()), "已开课");
              stop(key, "教务停课");
            }
            case "通知" -> {
              for (var b : roster(key)) notify(n(b, "student"), key, field(d, "body", 240));
            }
            case "教练签到" -> {
              ensure(
                  today(start)
                      && db.update(
                              "update lesson set teacher_time=? where id=? and teacher_time is null",
                              now(),
                              key)
                          == 1,
                  "仅能在上课当天登记一次");
            }
            default -> {
              batchAllowed(l);
              int changed = 0;
              for (var b : roster(key))
                if (n(b, "paid") == 0
                    && b.get("card") != null
                    && !s(b, "state").equals("候补")
                    && (op.equals("批量扣卡") || s(b, "state").equals("已签到"))) {
                  charge(b);
                  changed++;
                }
              ensure(changed > 0, "没有待扣记录");
            }
          }
        }
        case "取消预约", "点名", "签到", "扣卡", "课评", "点评", "删除点评" -> {
          var b = get("select * from booking where id=?", key);
          var l = lesson(n(b, "lesson"));
          int st = n(b, "student");
          var start = time(l, "starts");
          if (u.student()) u.require(st == u.id() && List.of("取消预约", "签到", "点评").contains(op));
          else staff(u, l);
          switch (op) {
            case "取消预约" -> {
              ensure(
                  List.of("已预约", "候补").contains(s(b, "state"))
                      && start.minusMinutes(u.student() ? n(l, "cancel_min") : 0).isAfter(now()),
                  "不在可取消时间内");
              cancel(b, "已取消");
              if (s(b, "state").equals("已预约")) promote(l, s(b, "seat"));
            }
            case "点名", "签到" -> {
              if (op.equals("签到")) u.require(u.student() && s(l, "code").equals(d.get("code")));
              ensure(today(start) && s(b, "state").equals("已预约"), "仅上课当天未签到预约可登记");
              db.update("update booking set state='已签到',attended=? where id=?", now(), key);
              if (s(l, "mode").equals("签到")) charge(b);
            }
            case "扣卡" -> {
              batchAllowed(l);
              ensure(
                  b.get("card") != null && Set.of("已预约", "已签到", "缺席").contains(s(b, "state")),
                  "不可扣卡");
              charge(b);
            }
            default -> {
              ensure(s(b, "state").equals("已签到"), "请先签到");
              if (op.equals("课评"))
                db.update("update booking set feedback=? where id=?", field(d, "body", 240), key);
              else if (op.equals("删除点评")) {
                u.require(u.admin());
                db.update("update booking set review=null where id=?", key);
              } else {
                u.require(u.student());
                db.update("update booking set review=? where id=?", field(d, "body", 240), key);
              }
            }
          }
        }
        case "执行检查" -> {
          u.require(u.admin());
          process();
        }
        default -> throw new Problem("未知操作");
      }
    } catch (DateTimeException e) {
      throw new Problem("日期或时间格式不正确");
    }
    audit(u.login(), op, "ID " + key, "成功");
    return Map.of("id", key);
  }

  static boolean today(LocalDateTime start) {
    return start.toLocalDate().equals(now().toLocalDate());
  }

  void batchAllowed(Map<String, Object> l) {
    ensure(
        s(l, "mode").equals("批量") && !time(l, "starts").toLocalDate().isAfter(now().toLocalDate()),
        "仅上课当日及之后可批量扣卡");
  }

  List<Map<String, Object>> roster(int lesson) {
    return db.queryForList(
        "select * from booking where lesson=? and active_student is not null order by id", lesson);
  }

  void limit(int st, LocalDate begin, LocalDate end, int max, String name) {
    ensure(
        count(
                "select count(*) from booking b join lesson l on b.lesson=l.id where b.active_student=? and l.starts>=? and l.starts<?",
                st,
                begin,
                end)
            < max,
        name + "已达预约上限");
  }

  int reserve(Map<String, Object> l, int st, String seat, int requested, String note) {
    int k = n(l, "id");
    var start = time(l, "starts");
    var day = start.toLocalDate();
    var date = now().toLocalDate();
    ensure(
        "开放".equals(l.get("phase"))
            && start.minusMinutes(n(l, "cut")).isAfter(now())
            && !day.isAfter(date.plusDays(n(l, "days"))),
        "未在开放预约时段");
    checkStudent(st);
    ensure(
        count(
                "select count(*) from booking b join lesson l on l.id=b.lesson where b.active_student=? and l.starts<? and l.ends>?",
                st,
                l.get("ends"),
                start)
            == 0,
        "已有同节或重叠预约");
    var policy = get("select * from policy where id=1");
    limit(st, day, day.plusDays(1), n(policy, "daily"), "当日");
    var monday = day.with(DayOfWeek.MONDAY);
    limit(st, monday, monday.plusWeeks(1), n(policy, "weekly"), "本周");
    if (day.isBefore(date.plusWeeks(1)))
      limit(st, date, date.plusWeeks(1), n(policy, "upcoming"), "未来七日");
    if ("授权".equals(l.get("gate")))
      ensure(
          count("select count(*) from permit where student=? and course=?", st, l.get("course"))
              > 0,
          "未获课程授权");
    var used = new HashSet<String>();
    for (var b : roster(k)) if (b.get("seat") != null) used.add(s(b, "seat"));
    boolean wait = used.size() >= n(l, "capacity");
    if (wait) {
      ensure(n(l, "waitable") == 1 && seat.isEmpty(), "已满员，请刷新查看候补");
      seat = null;
    } else {
      var names = List.of(s(l, "seats").split(","));
      if (seat.isEmpty())
        seat =
            names.stream().filter(a -> !a.equals("-") && !used.contains(a)).findFirst().orElse("");
      ensure(names.contains(seat) && !seat.equals("-") && !used.contains(seat), "座位不可用，请重新选择");
    }
    Integer card = null;
    int qty = 0;
    if (n(l, "cost") > 0) {
      var candidates =
          db.queryForList(
              "select * from card where student=? and expires>=? and (?='' or plan=?) and (?=0 or id=?) and (unit='年卡' or balance-held>=?) order by expires,id",
              st,
              day,
              l.get("plan"),
              l.get("plan"),
              requested,
              requested,
              l.get("cost"));
      ensure(!candidates.isEmpty(), "无有效课程卡或可用余额不足");
      var a = candidates.getFirst();
      card = n(a, "id");
      qty = "年卡".equals(a.get("unit")) ? 0 : n(l, "cost");
      db.update("update card set held=held+? where id=?", qty, card);
    }
    db.update(
        "insert into booking(lesson,student,card,qty,seat,state,created,note) values(?,?,?,?,?,?,?,?)",
        k,
        st,
        card,
        qty,
        seat,
        wait ? "候补" : "已预约",
        now(),
        note);
    int booking = last();
    notify(st, k, wait ? "已加入候补" : "预约成功 · " + seat);
    notify(n(l, "coach"), k, wait ? "新增候补" : "新增预约");
    if (!wait && today(start) && "当天".equals(l.get("mode")))
      charge(get("select * from booking where id=?", booking));
    return booking;
  }

  void entry(Map<String, Object> b, String event, int delta) {
    db.update(
        "insert into ledger(booking,card,event,delta,balance,created) select ?,id,?,?,balance,? from card where id=?",
        b.get("id"),
        event,
        delta,
        now(),
        b.get("card"));
    notify(n(b, "student"), n(b, "lesson"), event + " · 预约 " + b.get("id"));
  }

  void charge(Map<String, Object> b) {
    if (b.get("card") == null) return;
    ensure(
        db.update(
                "update booking set paid=1 where id=? and paid=0 and state in ('已预约','已签到','缺席')",
                b.get("id"))
            == 1,
        "已扣卡或订单已失效");
    int qty = n(b, "qty");
    db.update("update card set held=held-?,balance=balance-? where id=?", qty, qty, b.get("card"));
    entry(b, "扣卡", -qty);
  }

  void release(Map<String, Object> b) {
    if (b.get("card") == null) return;
    if (n(b, "paid") == 1) {
      db.update("update card set balance=balance+? where id=?", b.get("qty"), b.get("card"));
      entry(b, "退卡", n(b, "qty"));
    } else db.update("update card set held=held-? where id=?", b.get("qty"), b.get("card"));
  }

  void cancel(Map<String, Object> b, String state) {
    release(b);
    db.update("update booking set state=?,paid=0 where id=?", state, b.get("id"));
    notify(n(b, "student"), n(b, "lesson"), state);
  }

  void promote(Map<String, Object> l, String seat) {
    int id = n(l, "id");
    for (var b : roster(id))
      if (s(b, "state").equals("候补")) {
        int st = n(b, "student");
        if (count(
                    "select count(*) from account where id=? and enabled=1 and (blocked_until is null or blocked_until<?)",
                    st,
                    now().toLocalDate())
                == 0
            || ("授权".equals(l.get("gate"))
                && count(
                        "select count(*) from permit where student=? and course=?",
                        st,
                        l.get("course"))
                    == 0)) {
          cancel(b, "资格失效");
          continue;
        }
        db.update("update booking set state='已预约',seat=? where id=?", seat, b.get("id"));
        notify(st, id, "候补成功 · " + seat);
        if (today(time(l, "starts")) && "当天".equals(l.get("mode"))) charge(b);
        break;
      }
  }

  void stop(int id, String reason) {
    db.update("update lesson set phase='停课',reason=? where id=?", reason, id);
    for (var b : roster(id)) cancel(b, reason);
    notify(n(lesson(id), "coach"), id, reason);
  }

  @Scheduled(fixedDelay = 30000, initialDelay = 5000)
  @Transactional
  public void tick() {
    lock();
    process();
  }

  void process() {
    var stamp = now();
    var list =
        db.queryForList(LESSON + "where l.phase in ('开放','暂停','进行中') order by l.starts,l.id");
    for (var l : list) {
      int id = n(l, "id");
      var start = time(l, "starts");
      if (start.isAfter(stamp)
          && s(l, "phase").equals("开放")
          && !start.toLocalDate().isAfter(stamp.toLocalDate().plusDays(n(l, "days")))) {
        for (var r :
            db.queryForList(
                "select * from routine r where course=? and coach=? and weekday=? and at_time=? and not exists(select 1 from attempt where routine=r.id and lesson=?) order by r.id",
                l.get("course"),
                l.get("coach"),
                start.getDayOfWeek().getValue(),
                start.toLocalTime().toString(),
                id)) {
          String result;
          try {
            result = "预约 " + reserve(l, n(r, "student"), "", 0, "每周固定");
          } catch (Problem e) {
            result = e.getMessage();
            notify(n(r, "student"), id, "固定约课未成功 · " + result);
          }
          db.update("insert into attempt values(?,?,?)", r.get("id"), id, result);
          audit("系统", "固定约课", "规则 " + r.get("id") + " · " + result, "成功");
        }
      }
      if (start.toLocalDate().isAfter(stamp.toLocalDate().plusDays(2))) continue;
      var rows = roster(id);
      boolean begun = !start.isAfter(stamp), ended = !time(l, "ends").isAfter(stamp);
      if (begun
          && !s(l, "phase").equals("进行中")
          && rows.stream().filter(b -> b.get("seat") != null).count() < n(l, "minimum")) {
        stop(id, "人数不足");
        audit("系统", "停课", "课次 " + id, "成功");
        continue;
      }
      for (var b : rows) {
        if ("候补".equals(b.get("state"))) {
          if (begun) cancel(b, "候补结束");
          continue;
        }
        if (n(l, "remind") > 0
            && !begun
            && n(b, "reminded") == 0
            && !start.minusHours(n(l, "remind")).isAfter(stamp)) {
          notify(n(b, "student"), id, "课前提醒");
          db.update("update booking set reminded=1 where id=?", b.get("id"));
        }
        if (!start.toLocalDate().isAfter(stamp.toLocalDate())
            && s(l, "mode").equals("当天")
            && n(b, "paid") == 0) charge(b);
        if (ended && "已预约".equals(b.get("state"))) {
          if (s(l, "mode").equals("签到")) release(b);
          db.update("update booking set state='缺席' where id=?", b.get("id"));
        }
      }
      if (begun) db.update("update lesson set phase=? where id=?", ended ? "已结束" : "进行中", id);
    }
  }
}
