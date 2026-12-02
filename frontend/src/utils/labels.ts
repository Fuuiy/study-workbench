import type {
  HabitFrequency,
  HabitLogStatus,
  HabitType,
  PlanStatus,
  ResourceCategory,
  ReviewType,
  TaskEnergy,
  TaskPriority,
  TaskStatus,
  TaskType,
} from '../api/types'

export const planStatusLabels: Record<PlanStatus, string> = {
  ACTIVE: '进行中',
  PAUSED: '暂停',
  DONE: '已完成',
}

export const studyCategories = ['考试', '技能', '阅读', '写作', '语言', '证书', '练习项目']
export const personalCategories = ['习惯', '兴趣', '创作', '生活', '挑战']
export const subjectOptions = ['未分类', '编程', '英语', '数学', '阅读', '写作', '兴趣', '生活', '资料']

export const taskTypeLabels: Record<TaskType, string> = {
  STUDY: '学习',
  PERSONAL: '个人计划',
  HABIT: '习惯',
  MATERIAL: '资料整理',
}

export const taskTypeOptions = (Object.keys(taskTypeLabels) as TaskType[]).map((value) => ({
  value,
  label: taskTypeLabels[value],
}))

export const priorityLabels: Record<TaskPriority, string> = {
  HIGH: '高',
  MEDIUM: '中',
  LOW: '低',
}

export const priorityOptions = (Object.keys(priorityLabels) as TaskPriority[]).map((value) => ({
  value,
  label: priorityLabels[value],
}))

export const taskStatusLabels: Record<TaskStatus, string> = {
  TODO: '待办',
  DOING: '进行中',
  DONE: '已完成',
  CANCELLED: '已取消',
}

export const taskStatusOptions = (Object.keys(taskStatusLabels) as TaskStatus[]).map((value) => ({
  value,
  label: taskStatusLabels[value],
}))

export const energyLabels: Record<TaskEnergy, string> = {
  LOW: '低',
  MEDIUM: '中',
  HIGH: '高',
}

export const energyOptions = (Object.keys(energyLabels) as TaskEnergy[]).map((value) => ({
  value,
  label: energyLabels[value],
}))

export const resourceCategoryLabels: Record<ResourceCategory, string> = {
  COURSE: '课程链接',
  NOTE: '笔记',
  FILE: '文件',
  BOOK: '书单',
  IDEA: '灵感',
  MISTAKE: '错题/难点',
}

export const resourceCategoryOptions = (Object.keys(resourceCategoryLabels) as ResourceCategory[]).map(
  (value) => ({ value, label: resourceCategoryLabels[value] }),
)

export const reviewTypeLabels: Record<ReviewType, string> = {
  DAY: '日复盘',
  WEEK: '周复盘',
  MONTH: '月复盘',
}

export const reviewQuestions: Record<ReviewType, string[]> = {
  DAY: ['今天最大的收获是什么？', '卡在哪里？（知识/注意力/情绪/时间）', '明天最重要的一件事是什么？'],
  WEEK: ['本周最大的进展是什么？', '最大的阻碍是什么？', '下周 3 个重点是什么？', '哪个习惯/计划需要调整？'],
  MONTH: ['本月最大的变化是什么？', '哪些计划出现了偏差？', '最该保留的习惯是什么？', '下月 1-3 个目标是什么？'],
}

export const habitTypeLabels: Record<HabitType, string> = {
  BINARY: '二值（做/没做）',
  QUANTITY: '数量（页/个）',
  DURATION: '时长（分钟）',
}

export const habitFrequencyLabels: Record<HabitFrequency, string> = {
  DAILY: '每天',
  WEEKLY_DAYS: '指定星期几',
  WEEKLY_COUNT: '每周 N 次',
  INTERVAL: '每 N 天',
}

export const habitFrequencyOptions = (Object.keys(habitFrequencyLabels) as HabitFrequency[]).map(
  (value) => ({ value, label: habitFrequencyLabels[value] }),
)

export const habitLogStatusLabels: Record<HabitLogStatus, string> = {
  DONE: '已打卡',
  SKIPPED: '跳过',
}

export const weekdayOptions = [
  { value: 1, label: '周一' },
  { value: 2, label: '周二' },
  { value: 3, label: '周三' },
  { value: 4, label: '周四' },
  { value: 5, label: '周五' },
  { value: 6, label: '周六' },
  { value: 7, label: '周日' },
]

const WORK_KEYWORDS = [
  '会议',
  '汇报',
  '周报',
  '月报',
  'KPI',
  'OKR',
  '绩效',
  '客户',
  '领导',
  '老板',
  '同事',
  '公司',
  '项目排期',
  '需求评审',
  '述职',
  '团建',
  '对接',
  '甲方',
  '乙方',
  '业务指标',
]

export function looksLikeWork(text: string): boolean {
  return WORK_KEYWORDS.some((keyword) => text.includes(keyword))
}

export function confirmNotWorkplace(text: string): boolean {
  if (!looksLikeWork(text)) {
    return true
  }
  return window.confirm(
    '这看起来像职场工作，建议改写为个人学习/成长任务。\n\n点击「确定」继续保存，点击「取消」返回修改。',
  )
}

export function formatDate(value: string | null | undefined): string {
  return value ? value.slice(0, 10) : '未设置'
}

export function formatDateTime(value: string | null | undefined): string {
  if (!value) {
    return '—'
  }
  return value.replace('T', ' ').slice(0, 16)
}

export function todayString(): string {
  const now = new Date()
  const local = new Date(now.getTime() - now.getTimezoneOffset() * 60000)
  return local.toISOString().slice(0, 10)
}

export function formatMinutes(minutes: number | null | undefined): string {
  if (!minutes) {
    return '0 分钟'
  }
  const hours = Math.floor(minutes / 60)
  const rest = minutes % 60
  if (hours === 0) {
    return `${rest} 分钟`
  }
  return rest === 0 ? `${hours} 小时` : `${hours} 小时 ${rest} 分钟`
}

export function weekdayLabel(date: string): string {
  const labels = ['周日', '周一', '周二', '周三', '周四', '周五', '周六']
  const parsed = new Date(`${date}T00:00:00`)
  return labels[parsed.getDay()]
}

export function formatChange(percent: number | null): string {
  if (percent === null) {
    return '上周无记录'
  }
  if (percent === 0) {
    return '与上周持平'
  }
  return percent > 0 ? `较上周 ↑ ${percent}%` : `较上周 ↓ ${Math.abs(percent)}%`
}
