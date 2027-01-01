package cn.zhuatech.classdesk;

import static cn.zhuatech.classdesk.Rules.*;

import jakarta.servlet.http.*;
import java.time.*;
import java.util.*;
import org.springframework.dao.*;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.annotation.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
class Api {
  final Book book;
  final JdbcTemplate db;
  final BCryptPasswordEncoder encoder;
  final String dummy;

  Api(Book book, JdbcTemplate db, BCryptPasswordEncoder encoder) {
    this.book = book;
    this.db = db;
    this.encoder = encoder;
    dummy = encoder.encode(UUID.randomUUID().toString());
  }

  User current(HttpServletRequest r) {
    var session = r.getSession(false);
    User u = book.active(session == null ? null : (User) session.getAttribute("user"), false);
    String expected = r.getHeader("X-Account");
    if (expected != null && !expected.equals(u.login())) throw new Problem(401, "登录账号已切换");
    return u;
  }

  void header(String h) {
    if (!"1".equals(h)) throw new Problem(403, "无效请求");
  }

  @PostMapping("/login")
  Object login(
      HttpServletRequest r,
      @RequestHeader(value = "X-ClassDesk", defaultValue = "") String h,
      @RequestBody Map<String, String> data) {
    header(h);
    String login = field(data, "login", 32), pass = field(data, "password", 72);
    if (data.get("password").getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72)
      throw new Problem("密码长度超限");
    var users =
        db.queryForList(
            "select id,login,label,passhash,kind,revision from account where login=? and enabled=1",
            login);
    boolean valid =
        encoder.matches(
            data.get("password"),
            users.isEmpty() ? dummy : users.getFirst().get("passhash").toString());
    if (!valid || users.isEmpty() || pass.isEmpty()) {
      book.audit("访客", "登录", "账号或密码错误", "失败");
      throw new Problem(401, "账号或密码错误");
    }
    var a = users.getFirst();
    var u =
        new User(
            (int) a.get("id"),
            (String) a.get("login"),
            (String) a.get("label"),
            (String) a.get("kind"),
            (int) a.get("revision"));
    if (u.student() != "student".equals(data.get("mode"))) throw new Problem(403, "请使用对应的登录入口");
    if (r.getSession(false) != null) r.getSession().invalidate();
    r.getSession(true).setAttribute("user", u);
    book.audit(u.login(), "登录", u.kind(), "成功");
    return u;
  }

  @PostMapping("/logout")
  Object logout(
      HttpServletRequest r, @RequestHeader(value = "X-ClassDesk", defaultValue = "") String h) {
    header(h);
    if (r.getSession(false) != null) r.getSession().invalidate();
    return Map.of("ok", true);
  }

  @GetMapping("/session")
  Object session(HttpServletRequest r) {
    var u = current(r);
    return Map.of("user", u);
  }

  @PostMapping("/command")
  Object command(
      HttpServletRequest r,
      @RequestHeader(value = "X-ClassDesk", defaultValue = "") String h,
      @RequestBody Map<String, String> data) {
    header(h);
    var u = current(r);
    try {
      Object answer = book.command(u, data);
      if ("改密".equals(data.get("op"))) r.getSession().invalidate();
      return answer;
    } catch (Problem | DataAccessException e) {
      String op = Objects.toString(data.get("op"), "");
      book.audit(
          u.login(),
          op.matches("预约|取消预约|停课|签到|批量扣卡|冻结|改密|排课|发卡|点名|编辑课程|编辑教室|扣卡") ? op : "请求",
          Objects.toString(data.get("id"), "").matches("[0-9]{1,9}") ? "ID " + data.get("id") : "—",
          e instanceof Problem p && p.status == 403 ? "拒绝" : "失败");
      throw e;
    }
  }

  @ExceptionHandler(Problem.class)
  ResponseEntity<?> problem(Problem p) {
    return ResponseEntity.status(p.status).body(Map.of("message", p.getMessage()));
  }

  @ExceptionHandler(DuplicateKeyException.class)
  ResponseEntity<?> duplicate() {
    return ResponseEntity.status(409).body(Map.of("message", "账号、名称、座位或记录重复，请刷新核对"));
  }

  @ExceptionHandler(DataAccessException.class)
  ResponseEntity<?> unavailable() {
    return ResponseEntity.status(503).body(Map.of("message", "数据库繁忙，请刷新核对后重试"));
  }

  @GetMapping("/page")
  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public Object page(
      HttpServletRequest r,
      @RequestParam String kind,
      @RequestParam(defaultValue = "1") int page,
      @RequestParam(defaultValue = "") String q,
      @RequestParam(defaultValue = "") String date,
      @RequestParam(defaultValue = "") String state,
      @RequestParam(defaultValue = "0") int lesson,
      @RequestParam(defaultValue = "0") int coach,
      @RequestParam(defaultValue = "0") int course) {
    User u = current(r);
    if (page < 1 || page > 100000 || q.length() > 60 || date.length() > 10 || state.length() > 20)
      throw new Problem("查询条件无效");
    String teacher = u.kind().equals("coach") ? " and l.coach=" + u.id() : "";
    String own = u.student() ? " and a.id=" + u.id() : "";
    String base =
        " from lesson l join course c on c.id=l.course join account t on t.id=l.coach join room r on r.id=l.room ";
    String common =
        "c.title,t.label coach_name,r.title room_name,l.starts,l.ends,c.mode,l.coach,l.course";
    String detail =
        teacher
            + (lesson > 0 ? " and l.id=" + lesson : "")
            + (coach > 0 ? " and l.coach=" + coach : "")
            + (course > 0 ? " and l.course=" + course : "");
    String query, search, sort = "id desc", day = "created";
    var out = new HashMap<String, Object>();
    switch (kind) {
      case "lessons" -> {
        query =
            "select l.id,"
                + common
                + ",l.phase state,l.capacity,l.minimum,l.reason,l.teacher_time,r.nr,r.nc,r.color,r.seats,c.gate,c.plan,c.cost,c.days,c.cut,c.cancel_min,c.remind,c.waitable,c.bio,t.bio coach_bio,(select group_concat(active_seat order by id) from booking where lesson=l.id) occupied,(select count(*) from booking where lesson=l.id and state='候补') waiting"
                + (u.student()
                    ? ",(select state from booking where lesson=l.id and active_student="
                        + u.id()
                        + ") mine"
                    : ",l.code")
                + base
                + "where 1=1"
                + detail;
        day = "starts";
        sort = "case when ends >= '" + now() + "' then 0 else 1 end,starts,id";
        search = "title,coach_name,room_name";
      }
      case "bookings" -> {
        query =
            "select b.id,b.lesson,"
                + common
                + ",a.label student_name,a.login,b.seat,b.qty,b.card,b.paid,b.state,b.created,b.attended,b.note,b.feedback,b.review,if(b.state='候补',(select count(*) from booking w where w.lesson=b.lesson and w.state='候补' and w.id<=b.id),null) position_no"
                + base
                + " join booking b on b.lesson=l.id join account a on a.id=b.student where 1=1"
                + detail
                + own;
        day = "starts";
        search = "title,student_name,login,coach_name";
        if (lesson > 0) sort = "id";
      }
      case "courses" -> {
        query = "select c.*,gate state from course c";
        search = "title,bio,plan";
      }
      case "coaches" -> {
        query = "select id,label,bio,'授课教练' state from account where enabled=1 and kind='coach'";
        search = "label,bio";
      }
      case "rooms" -> {
        u.require(u.admin());
        query = "select r.*,'已配置' state from room r";
        search = "title";
      }
      case "accounts" -> {
        u.require(u.admin());
        query =
            "select a.id,a.label,a.login,a.kind,a.bio,a.created,a.blocked_until,if(enabled=1,'正常','已冻结') state from account a where kind<>'admin'";
        search = "label,login,kind";
        out.put("policy", db.queryForMap("select * from policy where id=1"));
      }
      case "cards" -> {
        u.require(u.admin() || u.student());
        query =
            "select k.*,a.label student_name,a.login,if(expires<'"
                + now().toLocalDate()
                + "','过期',if(balance=held and unit<>'年卡','已用尽','有效')) state from card k join account a on k.student=a.id where 1=1"
                + own;
        search = "student_name,login,plan";
      }
      case "ledger" -> {
        u.require(u.admin() || u.student());
        query =
            "select e.*,e.event state,k.plan,k.unit,a.label student_name,a.login from ledger e join card k on e.card=k.id join account a on a.id=k.student where 1=1"
                + own;
        search = "student_name,login,plan,booking";
      }
      case "notices" -> {
        query =
            "select m.id,m.body,m.created,c.title,l.starts,'站内' state from notice m join lesson l on m.lesson=l.id join course c on c.id=l.course where m.recipient="
                + u.id();
        search = "title,body";
      }
      case "audit" -> {
        u.require(u.admin());
        query = "select id,actor,event,target,result state,created from audit";
        search = "actor,event,target";
      }
      case "permits", "routines" -> {
        u.require(u.admin());
        boolean fixed = kind.equals("routines");
        query =
            "select p.id,a.label student_name,a.login,c.title,"
                + (fixed
                    ? "t.label coach_name,p.weekday,p.at_time,'每周' state from routine p join account t on p.coach=t.id"
                    : "'已授权' state from permit p")
                + " join account a on p.student=a.id join course c on p.course=c.id";
        search = "student_name,login,title";
      }
      case "daily", "monthly" -> {
        u.require(!u.student());
        String bucket =
            "date_format(l.starts,'" + (kind.equals("daily") ? "%Y-%m-%d" : "%Y-%m") + "')";
        query =
            "select min(l.id) id,"
                + bucket
                + " period,c.title,t.label coach_name,count(distinct l.id) sessions,count(distinct if(l.teacher_time is null,null,l.id)) teaching,count(b.active_seat) reserved,count(if(b.state='已签到',1,null)) attended,sum(ifnull(b.paid,0)) charged,count(if(b.state='缺席',1,null)) missed,'汇总' state"
                + base
                + "left join booking b on b.lesson=l.id where 1=1"
                + detail
                + " group by "
                + bucket
                + ",c.id,c.title,t.id,t.label";
        search = "title,coach_name,period";
        sort = "period desc,id";
      }
      default -> throw new Problem("未知列表");
    }
    String from = " from (" + query + ") records where 1=1";
    List<Object> args = new ArrayList<>();
    if (!q.isBlank()) {
      from += " and locate(?,concat_ws(' ', " + search + "))>0";
      args.add(q);
    }
    if (!state.isBlank()) {
      from += " and state=?";
      args.add(state);
    }
    if (!date.isBlank()) {
      if (!Set.of("bookings", "lessons", "audit", "notices", "ledger", "accounts").contains(kind)
          || !date.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) throw new Problem("请选择正确日期");
      from += " and date(" + day + ")=?";
      args.add(date);
    }
    out.put("total", db.queryForObject("select count(*)" + from, Long.class, args.toArray()));
    var rows =
        db.queryForList(
            "select *" + from + " order by " + sort + " limit 8 offset " + ((page - 1) * 8),
            args.toArray());
    for (var row : rows)
      row.replaceAll(
          (key, value) ->
              value instanceof java.sql.Timestamp t
                  ? t.toLocalDateTime().toString()
                  : value instanceof java.sql.Date dateValue
                      ? dateValue.toLocalDate().toString()
                      : value);
    out.put("rows", rows);
    out.put("clock", now().toString());
    return out;
  }
}
