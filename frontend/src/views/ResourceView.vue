<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import AlertBar from '../components/AlertBar.vue'
import AppModal from '../components/AppModal.vue'
import PageHeader from '../components/PageHeader.vue'
import StatePanel from '../components/StatePanel.vue'
import { api } from '../api/client'
import type { ResourceCategory, ResourceItem } from '../api/types'
import { formatDateTime, resourceCategoryLabels, resourceCategoryOptions } from '../utils/labels'

interface ResourceFormState {
  id: number | null
  title: string
  category: ResourceCategory
  url: string
  note: string
  tags: string
}

const resources = ref<ResourceItem[]>([])
const filter = ref<'ALL' | ResourceCategory>('ALL')
const loading = ref(true)
const loadError = ref('')
const actionError = ref('')
const modalOpen = ref(false)
const saving = ref(false)
const formError = ref('')

function emptyForm(): ResourceFormState {
  return { id: null, title: '', category: 'NOTE', url: '', note: '', tags: '' }
}

const form = ref<ResourceFormState>(emptyForm())

const filters = computed(() => [
  { value: 'ALL' as const, label: '全部' },
  ...resourceCategoryOptions.map((option) => ({ value: option.value, label: option.label })),
])

const filtered = computed(() =>
  filter.value === 'ALL'
    ? resources.value
    : resources.value.filter((item) => item.category === filter.value),
)

const emptyTitle = computed(() =>
  filter.value === 'ALL' ? '资料库还是空的' : `还没有「${resourceCategoryLabels[filter.value]}」资料`,
)

const emptyMessage = computed(() =>
  filter.value === 'ALL'
    ? '把今天的课程链接、笔记或灵感先存进来，比记住更重要。'
    : '换个分类看看，或者添加一条新资料。',
)

async function load() {
  loading.value = true
  loadError.value = ''
  try {
    resources.value = await api.get<ResourceItem[]>('/api/resources')
  } catch (e) {
    loadError.value = e instanceof Error ? e.message : String(e)
  } finally {
    loading.value = false
  }
}

function openCreate() {
  form.value = emptyForm()
  formError.value = ''
  modalOpen.value = true
}

function openEdit(resource: ResourceItem) {
  form.value = {
    id: resource.id,
    title: resource.title,
    category: resource.category,
    url: resource.url ?? '',
    note: resource.note ?? '',
    tags: resource.tags ?? '',
  }
  formError.value = ''
  modalOpen.value = true
}

async function submit() {
  if (!form.value.title.trim()) {
    formError.value = '请填写标题'
    return
  }
  saving.value = true
  formError.value = ''
  const payload = {
    title: form.value.title.trim(),
    category: form.value.category,
    url: form.value.url.trim() || null,
    note: form.value.note.trim() || null,
    tags: form.value.tags.trim() || null,
  }
  try {
    if (form.value.id === null) {
      await api.post<ResourceItem>('/api/resources', payload)
    } else {
      await api.put<ResourceItem>(`/api/resources/${form.value.id}`, payload)
    }
    modalOpen.value = false
    actionError.value = ''
    await load()
  } catch (e) {
    formError.value = e instanceof Error ? e.message : String(e)
  } finally {
    saving.value = false
  }
}

async function remove(resource: ResourceItem) {
  if (!window.confirm(`确定删除「${resource.title}」吗？`)) {
    return
  }
  try {
    await api.del(`/api/resources/${resource.id}`)
    actionError.value = ''
    await load()
  } catch (e) {
    actionError.value = e instanceof Error ? e.message : String(e)
  }
}

onMounted(load)
</script>

<template>
  <PageHeader
    eyebrow="模块 05"
    title="资料库"
    subtitle="课程链接、笔记、文件、书单、灵感、错题与难点，统一索引。"
  >
    <button class="btn ghost" type="button" :disabled="loading" @click="load">
      {{ loading ? '刷新中…' : '刷新' }}
    </button>
    <button class="btn" type="button" @click="openCreate">添加资料</button>
  </PageHeader>

  <div class="chips" aria-label="资料分类筛选">
    <button
      v-for="item in filters"
      :key="item.value"
      type="button"
      class="chip-btn"
      :class="{ active: filter === item.value }"
      :aria-pressed="filter === item.value"
      @click="filter = item.value"
    >
      {{ item.label }}
    </button>
  </div>

  <AlertBar v-if="actionError" :message="actionError" @dismiss="actionError = ''" />

  <StatePanel
    v-if="loadError"
    kind="error"
    title="资料加载失败"
    :message="loadError"
    @retry="load"
  />
  <StatePanel v-else-if="loading" kind="loading" title="正在加载资料…" />

  <div v-else-if="filtered.length" class="resource-grid">
    <article v-for="resource in filtered" :key="resource.id" class="resource-card">
      <header class="resource-head">
        <span class="chip">{{ resourceCategoryLabels[resource.category] }}</span>
        <span class="resource-time">{{ formatDateTime(resource.createdAt) }}</span>
      </header>
      <h3>
        <a v-if="resource.url" :href="resource.url" target="_blank" rel="noreferrer">{{ resource.title }}</a>
        <span v-else>{{ resource.title }}</span>
      </h3>
      <p class="resource-note">{{ resource.note || '还没有补充笔记' }}</p>
      <p v-if="resource.tags" class="resource-tags">
        <span v-for="tag in resource.tags.split(',')" :key="tag" class="tag">#{{ tag.trim() }}</span>
      </p>
      <footer class="row-actions">
        <button class="link-btn" type="button" @click="openEdit(resource)">编辑</button>
        <button class="link-btn danger" type="button" @click="remove(resource)">删除</button>
      </footer>
    </article>
  </div>

  <StatePanel v-else kind="empty" :title="emptyTitle" :message="emptyMessage">
    <template #action>
      <button v-if="filter !== 'ALL'" class="btn ghost" type="button" @click="filter = 'ALL'">
        查看全部
      </button>
      <button class="btn" type="button" @click="openCreate">添加资料</button>
    </template>
  </StatePanel>

  <AppModal
    v-if="modalOpen"
    :title="form.id === null ? '添加资料' : '编辑资料'"
    subtitle="先存下来，比记住更重要。"
    @close="modalOpen = false"
  >
    <div class="form-grid">
      <label class="field span-2">
        <span>标题</span>
        <input v-model="form.title" class="input" type="text" placeholder="例如：Spring Boot 官方文档" />
      </label>
      <label class="field">
        <span>分类</span>
        <select v-model="form.category" class="input">
          <option v-for="option in resourceCategoryOptions" :key="option.value" :value="option.value">
            {{ option.label }}
          </option>
        </select>
      </label>
      <label class="field">
        <span>链接（可选）</span>
        <input v-model="form.url" class="input" type="url" placeholder="https://" />
      </label>
      <label class="field span-2">
        <span>笔记 / 摘要</span>
        <textarea v-model="form.note" class="input textarea" rows="3" placeholder="记录关键结论、难点或下一步"></textarea>
      </label>
      <label class="field span-2">
        <span>标签（逗号分隔）</span>
        <input v-model="form.tags" class="input" type="text" placeholder="Spring,课程,第3章" />
      </label>
    </div>
    <p v-if="formError" class="alert error">{{ formError }}</p>
    <template #footer>
      <button class="btn ghost" type="button" @click="modalOpen = false">取消</button>
      <button class="btn" type="button" :disabled="saving" @click="submit">
        {{ saving ? '保存中…' : '保存资料' }}
      </button>
    </template>
  </AppModal>
</template>
