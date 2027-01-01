[中文](README.md) | [English](README.en.md)

# ClassDesk · Class scheduling and reservations

[上海如静知华信息科技有限公司 · ZhuaTech](https://www.zhuatech.cn/) · v1.0.0 · Spring Boot 4.0.7 · Vue 3 · MySQL 8.4

For a single studio, gym or training center. Staff schedule sessions and issue passes. Students choose a coach, class and seat. Coaches take attendance and leave feedback. The interface is in Chinese.

**Commercial licensing and customization** · WeChat zhuatech / zhuatech2 · [han@zhuatech.cn](mailto:han@zhuatech.cn) · [jack@zhuatech.cn](mailto:jack@zhuatech.cn) · WhatsApp [+86 17521234993](https://wa.me/8617521234993)

[Operator guide in Chinese](docs/operations.md) · [Non-commercial license](LICENSE)

![Timetable](docs/images/preview-1440.png)

## Student booking

Choose a coach or course and check times, room, available seats and pass rules. Both confirmed and waitlisted reservations hold units. The first eligible person in line takes the released seat.

<img src="docs/images/preview-student-390.png" width="230" alt="Mobile booking"> <img src="docs/images/coaches.png" width="230" alt="Coaches"> <img src="docs/images/courses.png" width="230" alt="Courses">

![Classroom seating](docs/images/seat.png)

<img src="docs/images/seat-mobile.png" width="230" alt="Seat selection"> <img src="docs/images/wait.png" width="230" alt="Waiting list"> <img src="docs/images/mine.png" width="230" alt="My bookings">

<img src="docs/images/receipt.png" width="230" alt="Booking details"> <img src="docs/images/card-mobile.png" width="230" alt="My passes"> <img src="docs/images/inbox.png" width="230" alt="Inbox">

## Scheduling and attendance

Set up rows, columns, aisles, seat names and colors for each room. Courses can be open, pass-only, restricted to a named plan or individually authorized. An underfilled class is cancelled at start time and any deductions are reversed.

![Room editor](docs/images/room-1440.png)

![New session](docs/images/schedule-editor.png)

<img src="docs/images/preview-390.png" width="230" alt="Mobile administration"> <img src="docs/images/room-390.png" width="230" alt="Mobile room editor"> <img src="docs/images/preview-student-360.png" width="230" alt="Small phone">

![Attendance](docs/images/attendance.png)

## Pass accounting

Choose automatic deductions on class day, on check-in or by staff in batches or individually. Students can review their passes and entries. Daily and monthly reports group sessions by course and coach and export to CSV.

![Usage ledger](docs/images/entries.png)

![Daily report](docs/images/daily.png)

![Monthly report](docs/images/monthly.png)

More views · [Laptop schedule](docs/images/preview-1366.png) · [Narrow console](docs/images/preview-360.png) · [Student timetable](docs/images/preview-student-1440.png) · [Classrooms](docs/images/rooms.png) · [Reservations](docs/images/roster.png) · [Pass management](docs/images/passes.png) · [Audit log](docs/images/audit.png) · [Accounts](docs/images/users.png) · [Course permissions](docs/images/permits.png) · [Weekly reservations](docs/images/repeat.png)

Screens use synthetic data. Notifications stay in the app. Collect payments offline. There is no WeChat, SMS, online payment, hardware or cross-location settlement integration.

## Installation

Node.js 24.19 · Docker Compose v2

```sh
node scripts/init-env.js
docker compose up -d --build --wait --wait-timeout 300
```

Open the [console](http://127.0.0.1:4358/admin.html) with admin and ADMIN_PASSWORD from your private .env. Add coaches, students, rooms and courses before issuing passes and scheduling sessions. The [student portal](http://127.0.0.1:4358/) limits personal records to their owner. Use same-origin HTTPS and secure cookies before exposing the service.

Independently implemented with reference to the [public product overview](https://www.sekahui.com/introduce/yuyue_kecheng.php) and slides. The demo required WeChat authorization. Authenticated third-party flows were not tested.

## Support and terms

Include versions, steps and sanitized screenshots in [issues](https://github.com/zhuatech-han/zhuatech-classdesk/issues). Include regression tests with contributions. Report security concerns privately to [han@zhuatech.cn](mailto:han@zhuatech.cn).

The source is available for personal study, technical research and non-commercial exchange. Commercial use, enterprise deployment and custom development require prior written authorization. Provided as is without warranty under the [ZhuaTech Non-Commercial Source License](LICENSE). [Third-party terms](vendor/README.md) remain in effect. Design process adapted from [unslop](https://github.com/heydamir/unslop) by Damir Sokolovsky (@heydamir), [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/).


| WeChat zhuatech | WeChat zhuatech2 |
| --- | --- |
| <img src="public/brand/wechat-zhuatech.png" width="180" alt="WeChat zhuatech"> | <img src="public/brand/wechat-zhuatech2.png" width="180" alt="WeChat zhuatech2"> |
