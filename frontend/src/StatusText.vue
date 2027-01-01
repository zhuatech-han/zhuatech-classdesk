<!-- 知华科技（上海如静知华信息科技有限公司） · https://www.zhuatech.cn/ · 商业授权微信 zhuatech / zhuatech2 -->
<script setup>
defineProps({ text: { type: String, required: true } });
</script>
<template>
  <span
    class="record-status"
    :class="{
      'record-status--success': [
        '成功',
        '启用',
        '正常',
        '开放',
        '已签到',
        '有效',
        '已预约',
        '已授权',
      ].includes(text),
      'record-status--pending': ['暂停', '候补', '已用尽'].includes(text),
      'record-status--error': [
        '失败',
        '拒绝',
        '已冻结',
        '停课',
        '缺席',
        '过期',
        '人数不足',
      ].includes(text),
    }"
    ><i class="record-status-dot" aria-hidden="true"></i>{{ text || "—" }}</span
  >
</template>
