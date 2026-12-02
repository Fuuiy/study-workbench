<script setup lang="ts">
withDefaults(
  defineProps<{
    kind: 'loading' | 'error' | 'empty'
    title?: string
    message?: string
    compact?: boolean
  }>(),
  {
    title: '',
    message: '',
    compact: false,
  },
)

const emit = defineEmits<{ (e: 'retry'): void }>()
</script>

<template>
  <div
    v-if="kind === 'loading'"
    class="state-panel state-loading"
    :class="{ compact }"
    role="status"
    aria-live="polite"
  >
    <div class="skeleton-tiles" aria-hidden="true">
      <div v-for="index in 4" :key="index" class="skeleton-tile">
        <span class="skeleton sk-xs"></span>
        <span class="skeleton sk-lg"></span>
        <span class="skeleton sk-sm"></span>
      </div>
    </div>
    <div class="skeleton-block" aria-hidden="true">
      <span class="skeleton sk-sm"></span>
      <span class="skeleton sk-line"></span>
      <span class="skeleton sk-line short"></span>
    </div>
    <p class="state-loading-text">{{ title || '加载中…' }}</p>
  </div>

  <div
    v-else-if="kind === 'error'"
    class="state-panel state-error"
    :class="{ compact }"
    role="alert"
  >
    <span class="state-icon" aria-hidden="true">!</span>
    <p class="state-title">{{ title || '加载失败' }}</p>
    <p v-if="message" class="state-message">{{ message }}</p>
    <div class="state-actions">
      <button class="btn ghost" type="button" @click="emit('retry')">重新加载</button>
      <slot name="action" />
    </div>
  </div>

  <div v-else class="state-panel state-empty" :class="{ compact }">
    <span class="state-icon" aria-hidden="true">✦</span>
    <p class="state-title">{{ title || '这里还是空的' }}</p>
    <p v-if="message" class="state-message">{{ message }}</p>
    <div v-if="$slots.action" class="state-actions">
      <slot name="action" />
    </div>
  </div>
</template>
