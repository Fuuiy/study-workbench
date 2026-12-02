<script setup lang="ts">
import { onBeforeUnmount, ref, watch } from 'vue'
import { api } from '../api/client'

const props = defineProps<{ src: string; alt?: string }>()

const objectUrl = ref('')
const failed = ref(false)
const loading = ref(true)

function revoke() {
  if (objectUrl.value) {
    URL.revokeObjectURL(objectUrl.value)
    objectUrl.value = ''
  }
}

async function load() {
  revoke()
  failed.value = false
  loading.value = true
  try {
    const blob = await api.blob(props.src)
    objectUrl.value = URL.createObjectURL(blob)
  } catch {
    failed.value = true
  } finally {
    loading.value = false
  }
}

watch(() => props.src, load, { immediate: true })
onBeforeUnmount(revoke)
</script>

<template>
  <img v-if="objectUrl" :src="objectUrl" :alt="alt || '帖子图片'" loading="lazy" />
  <div v-else class="post-image-placeholder">
    {{ failed ? '图片加载失败' : loading ? '加载中…' : '暂无图片' }}
  </div>
</template>
