<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { login, register } from '../api/auth'

type Mode = 'login' | 'register'

const router = useRouter()
const route = useRoute()

const mode = ref<Mode>('login')
const username = ref('')
const password = ref('')
const displayName = ref('')
const applyNote = ref('')
const submitting = ref(false)
const error = ref('')
const notice = ref('')

const submitText = computed(() => {
  if (submitting.value) {
    return mode.value === 'login' ? '登录中…' : '提交中…'
  }
  return mode.value === 'login' ? '进入工作台' : '提交注册申请'
})

function switchMode(next: Mode) {
  mode.value = next
  error.value = ''
  notice.value = ''
}

async function submit() {
  const name = username.value.trim()
  if (!name) {
    error.value = '请填写用户名'
    return
  }
  if (!password.value) {
    error.value = '请填写密码'
    return
  }
  if (mode.value === 'register' && !/^(?=.*[A-Za-z])(?=.*\d).{8,64}$/.test(password.value.trim())) {
    error.value = '密码需为 8-64 位，且同时包含字母和数字'
    return
  }
  submitting.value = true
  error.value = ''
  notice.value = ''
  try {
    if (mode.value === 'login') {
      await login(name, password.value)
    } else {
      await register(name, password.value, displayName.value.trim(), applyNote.value.trim())
      // 注册成功但账号待审核：不进入工作台，回到登录页等待管理员通过
      notice.value = '注册申请已提交，账号正在审核中；管理员通过后即可登录。'
      mode.value = 'login'
      password.value = ''
      displayName.value = ''
      applyNote.value = ''
      return
    }
    const redirect = route.query.redirect
    const target =
      typeof redirect === 'string' && redirect.startsWith('/') && !redirect.startsWith('/login')
        ? redirect
        : '/'
    await router.replace(target)
  } catch (e) {
    error.value = e instanceof Error ? e.message : String(e)
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <div class="login-shell">
    <section class="login-panel">
      <header class="login-brand">
        <span class="brand-mark">学</span>
        <div>
          <strong>个人学习工作台</strong>
          <p>学习 · 成长 · 复盘</p>
        </div>
      </header>

      <div class="login-tabs" role="tablist">
        <button
          type="button"
          role="tab"
          :class="{ active: mode === 'login' }"
          :aria-selected="mode === 'login'"
          @click="switchMode('login')"
        >
          登录
        </button>
        <button
          type="button"
          role="tab"
          :class="{ active: mode === 'register' }"
          :aria-selected="mode === 'register'"
          @click="switchMode('register')"
        >
          注册
        </button>
      </div>

      <form class="login-form" @submit.prevent="submit">
        <label class="field">
          <span>用户名</span>
          <input
            v-model="username"
            class="input"
            type="text"
            autocomplete="username"
            placeholder="3-32 位字母、数字或下划线"
          />
        </label>

        <label v-if="mode === 'register'" class="field">
          <span>昵称（可选）</span>
          <input v-model="displayName" class="input" type="text" placeholder="显示在侧边栏的名字" />
        </label>

        <label class="field">
          <span>密码</span>
          <input
            v-model="password"
            class="input"
            type="password"
            :autocomplete="mode === 'login' ? 'current-password' : 'new-password'"
            placeholder="8-64 位，含字母和数字"
          />
        </label>

        <label v-if="mode === 'register'" class="field">
          <span>申请说明（选填，最多 200 字）</span>
          <textarea
            v-model="applyNote"
            class="input login-apply-note"
            rows="3"
            maxlength="200"
            placeholder="简单说说想用这个工作台做什么，管理员审批时会看到"
          />
          <small class="muted">{{ applyNote.length }}/200</small>
        </label>

        <p v-if="notice" class="alert success">{{ notice }}</p>
        <p v-if="error" class="alert error">{{ error }}</p>

        <button class="btn login-submit" type="submit" :disabled="submitting">
          {{ submitText }}
        </button>
      </form>

      <p class="login-hint">
        计划、任务、习惯、复盘与资料都只属于自己的账号。新注册账号需管理员审核通过后才能登录。
      </p>
    </section>
  </div>
</template>
