<script setup lang="ts">
import { nextTick, onMounted, ref, watch } from 'vue'
import StatePanel from '../components/StatePanel.vue'
import { api } from '../api/client'
import type { PublicShare } from '../api/types'
import { downloadShareCard, drawShareCard } from '../utils/shareCard'

const props = defineProps<{ token: string }>()

const share = ref<PublicShare | null>(null)
const loading = ref(true)
const error = ref('')
const cardReady = ref(false)
const canvasRef = ref<HTMLCanvasElement | null>(null)

async function load() {
  loading.value = true
  error.value = ''
  cardReady.value = false
  share.value = null
  try {
    share.value = await api.get<PublicShare>(`/api/public/shares/${encodeURIComponent(props.token)}`)
    loading.value = false
    await nextTick()
    if (canvasRef.value) {
      await drawShareCard(canvasRef.value, share.value, window.location.href)
      cardReady.value = true
    }
  } catch (e) {
    error.value = e instanceof Error ? e.message : String(e)
  } finally {
    loading.value = false
  }
}

function download() {
  if (!canvasRef.value || !share.value) {
    return
  }
  downloadShareCard(canvasRef.value, `学习成果-${share.value.type}-${share.value.shareDate || 'card'}.png`)
}

watch(() => props.token, load)
onMounted(load)
</script>

<template>
  <div class="share-page">
    <header class="share-page-brand">
      <span class="brand-mark">学</span>
      <div>
        <strong>个人学习工作台</strong>
        <p>学习成果分享</p>
      </div>
    </header>

    <StatePanel
      v-if="error"
      kind="empty"
      title="分享已关闭或不存在"
      :message="error"
    />
    <StatePanel v-else-if="loading" kind="loading" compact title="正在打开分享…" />

    <section v-else-if="share" class="share-public">
      <canvas ref="canvasRef" class="share-canvas" aria-label="学习成果分享卡"></canvas>
      <div class="share-public-actions">
        <p class="muted">公开只读 · 只展示这一条学习成果</p>
        <button class="btn" type="button" :disabled="!cardReady" @click="download">
          {{ cardReady ? '下载图片' : '绘制中…' }}
        </button>
      </div>
    </section>

    <p class="share-page-foot">个人学习工作台 · 学习 · 成长 · 复盘</p>
  </div>
</template>
