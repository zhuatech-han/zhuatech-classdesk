<script setup>
defineProps({ room: { type: Object, required: true }, selectable: Boolean });
const seat = defineModel({ type: String, default: "" });
</script>
<template>
  <div class="seatmap">
    <div class="stage">讲台</div>
    <div
      class="seats"
      :style="{
        '--room': room.color,
        gridTemplateColumns:
          'repeat(' +
          Math.min(Math.max(1, Number(room.nc) || 1), 12) +
          ', minmax(40px,1fr))',
      }"
    >
      <template v-for="(a, i) in (room.seats || '').split(',')" :key="i"
        ><span v-if="a === '-'"></span
        ><button
          v-else
          type="button"
          :class="{ static: !selectable }"
          :disabled="(room.occupied || '').split(',').includes(a)"
          :aria-pressed="seat === a"
          @click="selectable && (seat = seat === a ? '' : a)"
        >
          {{ a }}
        </button></template
      >
    </div>
    <div v-if="selectable" class="guide">
      灰色已占用　{{ seat ? "已选 " + seat : "未选座时自动分配" }}
    </div>
  </div>
</template>
