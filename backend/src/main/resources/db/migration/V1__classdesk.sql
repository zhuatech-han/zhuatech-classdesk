CREATE TABLE policy(id int primary key, daily int, weekly int, upcoming int);
INSERT INTO policy VALUES(1,5,20,20);
CREATE TABLE account(id int primary key auto_increment,login varchar(32) unique not null,label varchar(36) not null,kind varchar(16) not null,passhash varchar(100) not null,enabled int default 1,revision int default 1,bio varchar(240) default '',blocked_until date,created datetime not null);
CREATE TABLE audit(id bigint primary key auto_increment,actor varchar(48),event varchar(32),target varchar(240),result varchar(12),created datetime);
CREATE TABLE room(id int primary key auto_increment,title varchar(40) unique,nr int,nc int,seats text,color char(7),rev int default 1);
CREATE TABLE course(id int primary key auto_increment,title varchar(40) unique,bio varchar(240),gate varchar(16),plan varchar(36),mode varchar(16),cost int,days int,cut int,cancel_min int,remind int,waitable int,rev int default 1);
CREATE TABLE lesson(id int primary key auto_increment,course int not null,coach int not null,room int not null,starts datetime,ends datetime,capacity int,minimum int,phase varchar(16) default '开放',code char(36),teacher_time datetime,reason varchar(80),index(starts),foreign key(course) references course(id),foreign key(room) references room(id),foreign key(coach) references account(id));
CREATE TABLE permit(id int primary key auto_increment,student int,course int,unique(student,course),foreign key(student) references account(id),foreign key(course) references course(id));
CREATE TABLE card(id int primary key auto_increment,student int,plan varchar(36),unit varchar(12),balance int,held int default 0,expires date,foreign key(student) references account(id),check(balance>=held and held>=0));
CREATE TABLE booking(id int primary key auto_increment,lesson int,student int,card int,qty int,seat varchar(24),state varchar(16),paid int default 0,created datetime,attended datetime,reminded int default 0,feedback varchar(240),review varchar(240),note varchar(100),
 active_student int generated always as (if(state in ('已预约','已签到','候补','缺席'),student,null)) stored,
 active_seat varchar(24) generated always as (if(state in ('已预约','已签到','缺席'),seat,null)) stored,
 unique(lesson,active_student),unique(lesson,active_seat),foreign key(student) references account(id),foreign key(card) references card(id),foreign key(lesson) references lesson(id));
CREATE TABLE ledger(id int primary key auto_increment,booking int,card int,event varchar(16),delta int,balance int,created datetime,unique(booking,event), foreign key(booking) references booking(id),foreign key(card) references card(id));
CREATE TABLE notice(id int primary key auto_increment,recipient int,lesson int,body varchar(280),created datetime,index(recipient),foreign key(lesson) references lesson(id));
CREATE TABLE routine(id int primary key auto_increment,student int,course int,coach int,weekday int,at_time char(5),unique(student,course,coach,weekday,at_time),foreign key(course) references course(id),foreign key(student) references account(id),foreign key(coach) references account(id));
CREATE TABLE attempt(routine int,lesson int,result varchar(120),primary key(routine,lesson));
