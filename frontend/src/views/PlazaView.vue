<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import PageHeader from '../components/PageHeader.vue'
import StatePanel from '../components/StatePanel.vue'
import UserAvatar from '../components/UserAvatar.vue'
import AuthImage from '../components/AuthImage.vue'
import { api } from '../api/client'
import { authState } from '../api/auth'
import type {
  PageResult,
  Plan,
  PostCommentItem,
  PostDetail,
  PostInteraction,
  PostItem,
  PostStudyStatus,
} from '../api/types'
import { formatDateTime } from '../utils/labels'

const PAGE_SIZE = 10
const COMMENT_PAGE_SIZE = 20

const posts = ref<PostItem[]>([])
const plans = ref<Plan[]>([])
const sort = ref<'latest' | 'hot'>('latest')
const loading = ref(true)
const loadingMore = ref(false)
const feedPage = ref(1)
const feedTotal = ref(0)
const feedHasMore = ref(false)
const error = ref('')
const notice = ref('')

const posting = ref(false)
const content = ref('')
const selectedPlanId = ref<number | ''>('')
const studyStatus = ref<PostStudyStatus>('ONGOING')
const selectedFiles = ref<File[]>([])
const previews = ref<string[]>([])
const fileInput = ref<HTMLInputElement | null>(null)

const activePostId = ref<number | null>(null)
const detail = ref<PostDetail | null>(null)
const comments = ref<PostCommentItem[]>([])
const commentPage = ref(1)
const commentsHasMore = ref(false)
const commentsLoadingMore = ref(false)
const detailLoading = ref(false)
const commentDraft = ref('')
const commentBusy = ref(false)
const busyId = ref<number | null>(null)

const currentId = computed(() => authState.user?.id)
const selectedPlan = computed(() =>
  selectedPlanId.value === '' ? null : plans.value.find((plan) => plan.id === Number(selectedPlanId.value)) || null,
)
const remaining = computed(() => 9 - selectedFiles.value.length)

const studyStatusLabels: Record<PostStudyStatus, string> = {
  ONGOING: '进行中',
  COMPLETED: '已完成',
}

function feedUrl(page: number) {
  return `/api/posts?sort=${sort.value}&page=${page}&size=${PAGE_SIZE}`
}

async function loadFeed(page = 1) {
  error.value = ''
  try {
    const result = await api.get<PageResult<PostItem>>(feedUrl(page))
    posts.value = page === 1 ? result.items : [...posts.value, ...result.items]
    feedPage.value = result.page
    feedTotal.value = result.total
    feedHasMore.value = result.hasMore
  } catch (e) {
    error.value = e instanceof Error ? e.message : String(e)
  }
}

async function loadMoreFeed() {
  if (loadingMore.value || !feedHasMore.value) {
    return
  }
  loadingMore.value = true
  try {
    await loadFeed(feedPage.value + 1)
  } finally {
    loadingMore.value = false
  }
}

async function loadAll() {
  loading.value = true
  error.value = ''
  try {
    const [feed, studyPlans] = await Promise.all([
      api.get<PageResult<PostItem>>(feedUrl(1)),
      api.get<Plan[]>('/api/plans?kind=STUDY'),
    ])
    posts.value = feed.items
    feedPage.value = feed.page
    feedTotal.value = feed.total
    feedHasMore.value = feed.hasMore
    plans.value = studyPlans
  } catch (e) {
    error.value = e instanceof Error ? e.message : String(e)
  } finally {
    loading.value = false
  }
}

function switchSort(next: 'latest' | 'hot') {
  if (sort.value === next) {
    return
  }
  sort.value = next
  void loadFeed()
}

function onFilesChange(event: Event) {
  const input = event.target as HTMLInputElement
  const incoming = Array.from(input.files || [])
  input.value = ''
  notice.value = ''
  for (const file of incoming) {
    if (selectedFiles.value.length >= 9) {
      notice.value = '最多上传 9 张图片'
      break
    }
    if (!['image/jpeg', 'image/png', 'image/webp'].includes(file.type)) {
      notice.value = '仅支持 jpg、png、webp 图片'
      continue
    }
    if (file.size > 5 * 1024 * 1024) {
      notice.value = '单张图片不能超过 5MB'
      continue
    }
    selectedFiles.value.push(file)
    previews.value.push(URL.createObjectURL(file))
  }
}

function removeImage(index: number) {
  URL.revokeObjectURL(previews.value[index])
  previews.value.splice(index, 1)
  selectedFiles.value.splice(index, 1)
}

function resetComposer() {
  content.value = ''
  selectedPlanId.value = ''
  studyStatus.value = 'ONGOING'
  previews.value.forEach((url) => URL.revokeObjectURL(url))
  previews.value = []
  selectedFiles.value = []
}

async function submitPost() {
  notice.value = ''
  if (!content.value.trim()) {
    notice.value = '写点学习过程再发布吧'
    return
  }
  if (selectedPlan.value) {
    studyStatus.value = studyStatus.value || 'ONGOING'
  }
  posting.value = true
  try {
    const form = new FormData()
    form.append('content', content.value.trim())
    if (selectedPlan.value) {
      form.append('planId', String(selectedPlan.value.id))
      form.append('studyStatus', studyStatus.value)
    }
    selectedFiles.value.forEach((file) => form.append('images', file))
    await api.postForm<PostItem>('/api/posts', form)
    await loadFeed(1)
    resetComposer()
    notice.value = '已发布到学习广场'
    if (fileInput.value) {
      fileInput.value.value = ''
    }
  } catch (e) {
    notice.value = e instanceof Error ? e.message : String(e)
  } finally {
    posting.value = false
  }
}

async function toggleLike(post: PostItem) {
  if (busyId.value === post.id) {
    return
  }
  busyId.value = post.id
  try {
    const state = await api.post<PostInteraction>(`/api/posts/${post.id}/like`, {})
    applyInteraction(post, state)
  } catch (e) {
    notice.value = e instanceof Error ? e.message : String(e)
  } finally {
    busyId.value = null
  }
}

async function toggleFavorite(post: PostItem) {
  if (busyId.value === post.id) {
    return
  }
  busyId.value = post.id
  try {
    const state = await api.post<PostInteraction>(`/api/posts/${post.id}/favorite`, {})
    applyInteraction(post, state)
  } catch (e) {
    notice.value = e instanceof Error ? e.message : String(e)
  } finally {
    busyId.value = null
  }
}

function applyInteraction(post: PostItem, state: PostInteraction) {
  post.liked = state.liked
  post.favorited = state.favorited
  post.likeCount = state.likeCount
  post.favoriteCount = state.favoriteCount
  if (detail.value && detail.value.post.id === post.id) {
    detail.value.post.liked = state.liked
    detail.value.post.favorited = state.favorited
    detail.value.post.likeCount = state.likeCount
    detail.value.post.favoriteCount = state.favoriteCount
  }
}

async function openComments(post: PostItem) {
  if (activePostId.value === post.id) {
    activePostId.value = null
    detail.value = null
    comments.value = []
    return
  }
  activePostId.value = post.id
  detail.value = null
  comments.value = []
  commentDraft.value = ''
  detailLoading.value = true
  try {
    const result = await api.get<PostDetail>(
      `/api/posts/${post.id}?commentPage=1&commentSize=${COMMENT_PAGE_SIZE}`,
    )
    detail.value = result
    comments.value = result.comments.items
    commentPage.value = result.comments.page
    commentsHasMore.value = result.comments.hasMore
  } catch (e) {
    notice.value = e instanceof Error ? e.message : String(e)
  } finally {
    detailLoading.value = false
  }
}

async function loadMoreComments(post: PostItem) {
  if (commentsLoadingMore.value || !commentsHasMore.value) {
    return
  }
  commentsLoadingMore.value = true
  try {
    const result = await api.get<PageResult<PostCommentItem>>(
      `/api/posts/${post.id}/comments?page=${commentPage.value + 1}&size=${COMMENT_PAGE_SIZE}`,
    )
    comments.value = [...comments.value, ...result.items]
    commentPage.value = result.page
    commentsHasMore.value = result.hasMore
  } catch (e) {
    notice.value = e instanceof Error ? e.message : String(e)
  } finally {
    commentsLoadingMore.value = false
  }
}

async function submitComment(post: PostItem) {
  const text = commentDraft.value.trim()
  if (!text) {
    return
  }
  commentBusy.value = true
  try {
    const created = await api.post<PostCommentItem>(`/api/posts/${post.id}/comments`, { content: text })
    if (detail.value && detail.value.post.id === post.id) {
      comments.value = [...comments.value, created]
      post.commentCount += 1
    }
    commentDraft.value = ''
  } catch (e) {
    notice.value = e instanceof Error ? e.message : String(e)
  } finally {
    commentBusy.value = false
  }
}

async function deleteComment(post: PostItem, comment: PostCommentItem) {
  if (!window.confirm('确定删除这条评论吗？')) {
    return
  }
  try {
    await api.del(`/api/posts/${post.id}/comments/${comment.id}`)
    if (detail.value) {
      comments.value = comments.value.filter((item) => item.id !== comment.id)
      post.commentCount = Math.max(post.commentCount - 1, 0)
    }
  } catch (e) {
    notice.value = e instanceof Error ? e.message : String(e)
  }
}

async function deletePost(post: PostItem) {
  if (!window.confirm('确定删除这条帖子吗？图片和评论会一起删除。')) {
    return
  }
  try {
    await api.del(`/api/posts/${post.id}`)
    posts.value = posts.value.filter((item) => item.id !== post.id)
    feedTotal.value = Math.max(feedTotal.value - 1, 0)
    if (activePostId.value === post.id) {
      activePostId.value = null
      detail.value = null
      comments.value = []
    }
    notice.value = '帖子已删除'
  } catch (e) {
    notice.value = e instanceof Error ? e.message : String(e)
  }
}

function canDeletePost(post: PostItem) {
  return post.authorId === currentId.value
}

function canDeleteComment(post: PostItem, comment: PostCommentItem) {
  return comment.authorId === currentId.value || post.authorId === currentId.value
}

function planStatusLabel(status: PostStudyStatus | null) {
  return status ? studyStatusLabels[status] : ''
}

onMounted(loadAll)
onBeforeUnmount(() => previews.value.forEach((url) => URL.revokeObjectURL(url)))
</script>

<template>
  <PageHeader
    eyebrow="模块 09"
    title="学习广场"
    subtitle="分享学习过程、阶段成果和计划进展；支持图片、点赞、收藏与评论。"
  >
    <button class="btn ghost" type="button" :disabled="loading" @click="loadAll">
      {{ loading ? '刷新中…' : '刷新' }}
    </button>
  </PageHeader>

  <p v-if="notice" class="alert success">{{ notice }}</p>
  <StatePanel v-if="error" kind="error" title="学习广场加载失败" :message="error" @retry="loadAll" />
  <StatePanel v-else-if="loading" kind="loading" title="正在加载学习广场…" />

  <template v-else>
    <section class="card post-composer">
      <div class="composer-head">
        <UserAvatar :name="authState.user?.displayName || authState.user?.username || '学习'" :size="42" />
        <div>
          <h3>分享此刻的学习</h3>
          <p class="muted">文字最多 2000 字，图片最多 9 张，单张不超过 5MB。</p>
        </div>
      </div>

      <textarea
        v-model="content"
        class="input post-textarea"
        rows="4"
        maxlength="2000"
        placeholder="今天学了什么？卡在哪里？有什么新发现？"
      ></textarea>
      <div class="composer-count">{{ content.length }} / 2000</div>

      <div class="composer-options">
        <label class="field post-plan-field">
          <span>关联计划 / 技能</span>
          <select v-model.number="selectedPlanId" class="input">
            <option value="">不关联</option>
            <option v-for="plan in plans" :key="plan.id" :value="plan.id">
              {{ plan.title }}（{{ plan.category }}）
            </option>
          </select>
        </label>

        <div v-if="selectedPlan" class="field">
          <span>学习状态</span>
          <div class="segmented">
            <button
              type="button"
              :class="{ active: studyStatus === 'ONGOING' }"
              @click="studyStatus = 'ONGOING'"
            >
              进行中
            </button>
            <button
              type="button"
              :class="{ active: studyStatus === 'COMPLETED' }"
              @click="studyStatus = 'COMPLETED'"
            >
              已完成
            </button>
          </div>
        </div>

        <div class="composer-upload">
          <input
            ref="fileInput"
            type="file"
            accept="image/jpeg,image/png,image/webp"
            multiple
            hidden
            @change="onFilesChange"
          />
          <button class="btn ghost" type="button" :disabled="remaining <= 0" @click="fileInput?.click()">
            添加图片（还可 {{ remaining }} 张）
          </button>
        </div>
      </div>

      <div v-if="previews.length" class="post-image-preview-grid">
        <figure v-for="(url, index) in previews" :key="url">
          <img :src="url" alt="待发布图片预览" />
          <button type="button" class="preview-remove" @click="removeImage(index)">移除</button>
        </figure>
      </div>

      <footer class="composer-foot">
        <span class="muted">{{ selectedPlan ? `关联「${selectedPlan.title}」` : '不关联计划也可以分享' }}</span>
        <button class="btn" type="button" :disabled="posting" @click="submitPost">
          {{ posting ? '发布中…' : '发布帖子' }}
        </button>
      </footer>
    </section>

    <div class="feed-toolbar">
      <div class="segmented">
        <button type="button" :class="{ active: sort === 'latest' }" @click="switchSort('latest')">最新</button>
        <button type="button" :class="{ active: sort === 'hot' }" @click="switchSort('hot')">热门</button>
      </div>
      <span class="muted">共 {{ feedTotal }} 条分享</span>
    </div>

    <StatePanel
      v-if="posts.length === 0"
      kind="empty"
      title="广场还没有帖子"
      message="发布第一条学习过程，让大家看到你的进步。"
    />

    <section
      v-for="post in posts"
      :key="post.id"
      class="card plaza-post"
    >
      <header class="post-head">
        <UserAvatar :name="post.authorName" :size="42" />
        <div class="post-author">
          <strong>{{ post.authorName }}</strong>
          <p>{{ formatDateTime(post.createdAt) }}</p>
        </div>
        <button
          v-if="canDeletePost(post)"
          class="mini-btn danger"
          type="button"
          @click="deletePost(post)"
        >
          删除
        </button>
      </header>

      <p class="post-content">{{ post.content }}</p>

      <div v-if="post.planTitle" class="post-plan-row">
        <span class="chip">{{ post.planTitle }}</span>
        <span v-if="post.studyStatus" class="chip subtle">{{ planStatusLabel(post.studyStatus) }}</span>
      </div>

      <div v-if="post.images.length" class="post-images" :class="`count-${post.images.length}`">
        <figure v-for="image in post.images" :key="image.url">
          <AuthImage :src="image.url" :alt="`${post.authorName} 的帖子图片`" />
        </figure>
      </div>

      <footer class="post-actions">
        <button
          type="button"
          class="post-action"
          :class="{ active: post.liked }"
          :disabled="busyId === post.id"
          @click="toggleLike(post)"
        >
          <span class="action-mark">赞</span> {{ post.likeCount }}
        </button>
        <button
          type="button"
          class="post-action"
          :class="{ active: post.favorited }"
          :disabled="busyId === post.id"
          @click="toggleFavorite(post)"
        >
          <span class="action-mark">藏</span> {{ post.favoriteCount }}
        </button>
        <button type="button" class="post-action" @click="openComments(post)">
          <span class="action-mark">评</span> {{ post.commentCount }}
        </button>
      </footer>

      <section v-if="activePostId === post.id" class="post-comments">
        <StatePanel v-if="detailLoading" kind="loading" compact title="正在加载评论…" />
        <template v-else-if="detail">
          <ul v-if="comments.length" class="comment-list">
            <li v-for="comment in comments" :key="comment.id">
              <UserAvatar :name="comment.authorName" :size="30" />
              <div class="comment-main">
                <div class="comment-head">
                  <strong>{{ comment.authorName }}</strong>
                  <span>{{ formatDateTime(comment.createdAt) }}</span>
                </div>
                <p>{{ comment.content }}</p>
              </div>
              <button
                v-if="canDeleteComment(post, comment)"
                class="link-btn"
                type="button"
                @click="deleteComment(post, comment)"
              >
                删除
              </button>
            </li>
          </ul>
          <p v-else class="muted comment-empty">还没有评论，来说点什么吧。</p>

          <div v-if="commentsHasMore" class="comment-more">
            <button class="btn ghost" type="button" :disabled="commentsLoadingMore" @click="loadMoreComments(post)">
              {{ commentsLoadingMore ? '加载中…' : '加载更多评论' }}
            </button>
          </div>

          <form class="comment-form" @submit.prevent="submitComment(post)">
            <input
              v-model="commentDraft"
              class="input"
              maxlength="500"
              placeholder="写下你的评论…"
            />
            <button class="btn" type="submit" :disabled="commentBusy">
              {{ commentBusy ? '发送中…' : '发送' }}
            </button>
          </form>
        </template>
      </section>
    </section>

    <div v-if="feedHasMore" class="feed-more">
      <button class="btn ghost" type="button" :disabled="loadingMore" @click="loadMoreFeed">
        {{ loadingMore ? '加载中…' : '加载更多' }}
      </button>
    </div>
  </template>
</template>
