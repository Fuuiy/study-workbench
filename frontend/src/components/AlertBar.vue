<script setup lang="ts">
defineProps<{ message: string }>()

const emit = defineEmits<{ (e: 'dismiss'): void }>()
</script>

<template>
  <div class="alert error alert-inline" role="alert">
    <span>{{ message }}</span>
    <button class="alert-close" type="button" aria-label="关闭提示" @click="emit('dismiss')">×</button>
  </div>
</template>
