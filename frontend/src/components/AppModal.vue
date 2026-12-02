<script setup lang="ts">
defineProps<{ title: string; subtitle?: string }>()

const emit = defineEmits<{ (e: 'close'): void }>()
</script>

<template>
  <div class="modal-mask" @click.self="emit('close')">
    <div class="modal">
      <header class="modal-head">
        <div>
          <h3>{{ title }}</h3>
          <p v-if="subtitle" class="modal-sub">{{ subtitle }}</p>
        </div>
        <button class="icon-btn" type="button" aria-label="关闭" @click="emit('close')">×</button>
      </header>
      <div class="modal-body">
        <slot />
      </div>
      <footer class="modal-foot">
        <slot name="footer" />
      </footer>
    </div>
  </div>
</template>
