<script setup lang="ts">
import { computed } from 'vue'

const props = withDefaults(
  defineProps<{
    name: string
    size?: number
  }>(),
  { size: 40 },
)

const palettes = [
  'linear-gradient(135deg, #6366f1, #22d3ee)',
  'linear-gradient(135deg, #8b5cf6, #ec4899)',
  'linear-gradient(135deg, #0ea5e9, #10b981)',
  'linear-gradient(135deg, #f59e0b, #ef4444)',
  'linear-gradient(135deg, #14b8a6, #6366f1)',
  'linear-gradient(135deg, #f472b6, #8b5cf6)',
]

const initial = computed(() => {
  const chars = Array.from((props.name || '').trim())
  return (chars[0] || '学').toUpperCase()
})

const palette = computed(() => {
  let hash = 0
  for (const char of Array.from(props.name || '学')) {
    hash = (hash * 31 + char.codePointAt(0)!) % 997
  }
  return palettes[hash % palettes.length]
})

const style = computed(() => ({
  width: `${props.size}px`,
  height: `${props.size}px`,
  fontSize: `${Math.round(props.size * 0.42)}px`,
  background: palette.value,
}))
</script>

<template>
  <span class="user-avatar" :style="style" :title="name">{{ initial }}</span>
</template>
