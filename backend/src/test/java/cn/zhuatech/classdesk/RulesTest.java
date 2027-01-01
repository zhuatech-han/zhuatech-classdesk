package cn.zhuatech.classdesk;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import org.junit.jupiter.api.Test;

class RulesTest {
  @Test
  void aisle() {
    assertEquals(4, Book.seats("甲,A2,-,B1", 2, 2).size());
  }

  @Test
  void repeated() {
    assertThrows(Problem.class, () -> Book.seats("A,a", 1, 2));
  }

  @Test
  void noPlace() {
    assertThrows(Problem.class, () -> Book.seats("-,-", 2, 1));
  }

  @Test
  void dimensions() {
    assertThrows(Problem.class, () -> Book.seats("A", 2, 2));
  }

  @Test
  void invalid() {
    assertThrows(Problem.class, () -> Book.seats("=A", 1, 1));
  }

  @Test
  void weak() {
    assertThrows(Problem.class, () -> Rules.password("123"));
  }

  @Test
  void longPass() {
    assertThrows(Problem.class, () -> Rules.password("课".repeat(25)));
  }

  @Test
  void limit() {
    assertThrows(Problem.class, () -> Book.integer(Map.of("cap", "0"), "cap", 1, 5));
  }

  @Test
  void mode() {
    assertThrows(Problem.class, () -> Book.choice(Map.of("op", "abc"), "op", "签到/批量"));
  }

  @Test
  void noAdmin() {
    assertThrows(Problem.class, () -> new User(1, "a", "学员", "student", 1).require(false));
  }
}
