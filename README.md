[中文](README.md) | [English](README.en.md)

# ClassDesk · 知华课程预约系统

[上海如静知华信息科技有限公司 · ZhuaTech](https://www.zhuatech.cn/) · v1.0.0 · Spring Boot 4.0.7 · Vue 3 · MySQL 8.4

适用于单店健身房、瑜伽馆和培训工作室。教务排课和发卡，学员按教练或课程选座，教练用当节名册点名、写课评。

**商业授权与定制开发** · 微信 zhuatech / zhuatech2 · [han@zhuatech.cn](mailto:han@zhuatech.cn) · [jack@zhuatech.cn](mailto:jack@zhuatech.cn) · WhatsApp [+86 17521234993](https://wa.me/8617521234993)

[部署与操作](docs/operations.md) · [非商业许可](LICENSE)

![教务课表](docs/images/preview-1440.png)

## 学员约课

选择教练或课程，查看日期、教室、余位和用卡规则。预约和候补都先占用卡次。有人取消时，第一位符合资格的候补学员获得原座位。

<img src="docs/images/preview-student-390.png" width="230" alt="手机约课"> <img src="docs/images/coaches.png" width="230" alt="教练简介"> <img src="docs/images/courses.png" width="230" alt="课程简介">

![桌面选座](docs/images/seat.png)

<img src="docs/images/seat-mobile.png" width="230" alt="选座"> <img src="docs/images/wait.png" width="230" alt="加入候补"> <img src="docs/images/mine.png" width="230" alt="我的预约">

<img src="docs/images/receipt.png" width="230" alt="预约详情"> <img src="docs/images/card-mobile.png" width="230" alt="学员课程卡"> <img src="docs/images/inbox.png" width="230" alt="站内通知">

## 排课与点名

按教室设置行列、座位名、过道和颜色。按课程选择公开、持卡、指定卡或单独授权。开课时人数不足则取消整节并退还扣次。

![教室布局](docs/images/room-1440.png)

![排课表单](docs/images/schedule-editor.png)

<img src="docs/images/preview-390.png" width="230" alt="手机排课"> <img src="docs/images/room-390.png" width="230" alt="手机配置"> <img src="docs/images/preview-student-360.png" width="230" alt="窄屏约课">

![教练点名](docs/images/attendance.png)

## 扣卡与核对

支持上课当天自动扣卡、签到扣卡、后台批量或逐笔扣卡。学员可查本人卡片和明细。教务可按课程与教练查看日报、月报，导出 CSV。

![扣退明细](docs/images/entries.png)

![日报](docs/images/daily.png)

![月报](docs/images/monthly.png)

更多实测页面 · [笔记本课表](docs/images/preview-1366.png) · [小屏管理](docs/images/preview-360.png) · [学员课表](docs/images/preview-student-1440.png) · [教室列表](docs/images/rooms.png) · [预约记录](docs/images/roster.png) · [课程卡管理](docs/images/passes.png) · [操作审计](docs/images/audit.png) · [账号管理](docs/images/users.png) · [课程授权](docs/images/permits.png) · [固定约课](docs/images/repeat.png)

页面使用虚构测试数据。通知只写入站内，收款由门店线下完成。未接入微信、短信、在线支付、硬件或跨店结算。

## 安装启动

Node.js 24.19 · Docker Compose v2

```sh
node scripts/init-env.js
docker compose up -d --build --wait --wait-timeout 300
```

打开 [教务端](http://127.0.0.1:4358/admin.html)，用 admin 和本机私有配置 .env 中的 ADMIN_PASSWORD 登录。先建立教练、学员、教室与课程，再发卡排课。[学员端](http://127.0.0.1:4358/) 只查看本人记录。公网部署前配置同源 HTTPS 和安全 Cookie。

参考[公开功能介绍](https://www.sekahui.com/introduce/yuyue_kecheng.php)与公开演示文档独立开发。体验入口要求微信授权，未实测对方登录后业务。

## 授权与联系

[问题反馈](https://github.com/zhuatech-han/zhuatech-classdesk/issues)请附版本、复现步骤和脱敏截图。贡献代码请附回归测试。安全问题请私下联系 [han@zhuatech.cn](mailto:han@zhuatech.cn)。

源码公开、非商业使用。软件按现状提供，使用条件及免责声明见 [LICENSE](LICENSE)，第三方版权与许可见 [Wind 资源说明](vendor/README.md)。界面设计流程参考 [unslop](https://github.com/heydamir/unslop)，Damir Sokolovsky（@heydamir），[CC BY 4.0](https://creativecommons.org/licenses/by/4.0/)。

本系统由知华科技（上海如静知华信息科技有限公司）提供公开源码学习版本，主要用于个人学习、技术研究与非商业交流。未经书面授权不得商用。企业信息化建设、中小企业数字化转型、中小企业 AI 转型、私有化部署、软件外包、软件项目外包、软件实施、FDE 外包、OPC 技术支持及深度定制开发，请访问知华科技官网 <https://www.zhuatech.cn/>，或添加微信 zhuatech、zhuatech2 咨询。

**商业授权或深度定制开发请联系知华科技**

| 微信 zhuatech | 微信 zhuatech2 |
| --- | --- |
| <img src="public/brand/wechat-zhuatech.png" width="180" alt="微信 zhuatech"> | <img src="public/brand/wechat-zhuatech2.png" width="180" alt="微信 zhuatech2"> |
