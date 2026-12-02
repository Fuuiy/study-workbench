export type PlanKind = 'STUDY' | 'PERSONAL'
export type PlanStatus = 'ACTIVE' | 'PAUSED' | 'DONE'

/** 后台管理页的账号列表项 */
export interface AdminUser {
  id: number
  username: string
  displayName: string
  isAdmin: boolean
  disabled: boolean
  applyNote: string | null
  reviewStatus: 'PENDING' | 'APPROVED' | 'REJECTED'
  reviewNote: string | null
  reviewedAt: string | null
  createdAt: string
}

/** 管理员操作审计日志 */
export interface AdminAuditLog {
  id: number
  operatorUsername: string
  action:
    | 'RESET_PASSWORD'
    | 'DISABLE_USER'
    | 'ENABLE_USER'
    | 'TAKE_DOWN_POST'
    | 'APPROVE_USER'
    | 'REJECT_USER'
  targetUsername: string
  detail: string
  createdAt: string
}

export interface Plan {
  id: number
  kind: PlanKind
  category: string
  title: string
  description: string | null
  targetDate: string | null
  weeklyHours: number | null
  progress: number
  status: PlanStatus
  createdAt: string
  updatedAt: string
}

export type TaskType = 'STUDY' | 'PERSONAL' | 'HABIT' | 'MATERIAL'
export type TaskPriority = 'HIGH' | 'MEDIUM' | 'LOW'
export type TaskStatus = 'TODO' | 'DOING' | 'DONE' | 'CANCELLED'
export type TaskEnergy = 'LOW' | 'MEDIUM' | 'HIGH'

export interface Task {
  id: number
  name: string
  type: TaskType
  subject: string
  planId: number | null
  target: string | null
  priority: TaskPriority
  isFocus: boolean
  plannedDate: string | null
  dueDate: string | null
  estimatedMinutes: number
  actualMinutes: number
  status: TaskStatus
  energy: TaskEnergy
  postponedCount: number
  notes: string | null
  createdAt: string
  completedAt: string | null
  overdue: boolean
}

export type ResourceCategory = 'COURSE' | 'NOTE' | 'FILE' | 'BOOK' | 'IDEA' | 'MISTAKE'

export interface ResourceItem {
  id: number
  title: string
  category: ResourceCategory
  url: string | null
  note: string | null
  tags: string | null
  createdAt: string
}

export type ReviewType = 'DAY' | 'WEEK' | 'MONTH'

export interface Review {
  id: number
  type: ReviewType
  periodStart: string
  periodEnd: string
  mood: number | null
  energy: number | null
  wins: string | null
  blockers: string | null
  nextFocus: string | null
  content: string | null
  createdAt: string
  updatedAt: string
}

export interface ReviewSummary {
  type: ReviewType
  periodStart: string
  periodEnd: string
  plannedTasks: number
  completedTasks: number
  studyMinutes: number
  habitDone: number
  habitExpected: number
  overdueTasks: number
  cancelledTasks: number
}

export type HabitType = 'BINARY' | 'QUANTITY' | 'DURATION'
export type HabitFrequency = 'DAILY' | 'WEEKLY_DAYS' | 'WEEKLY_COUNT' | 'INTERVAL'
export type HabitLogStatus = 'DONE' | 'SKIPPED'

export interface Habit {
  id: number
  name: string
  type: HabitType
  targetValue: number | null
  unit: string | null
  frequencyType: HabitFrequency
  frequencyConfig: string | null
  color: string | null
  icon: string | null
  archived: boolean
  todayStatus: HabitLogStatus | null
  todayValue: number | null
  weekDone: number
  weekExpected: number
  weekAdherence: number
}

export interface DailyMinutes {
  date: string
  label: string
  minutes: number
}

export interface Metrics {
  todayStudyMinutes: number
  weekStudyMinutes: number
  weekChangePercent: number | null
  commitmentCompletionRate: number
  dueCount: number
  dueDoneCount: number
  planExecutionRate: number
  plannedTaskCount: number
  plannedDoneCount: number
  durationCompletionRate: number
  estimationDeviation: number
  habitAdherenceRate: number
  habitDone: number
  habitExpected: number
  overdueTasks: number
  activeTasks: number
  postponedTotal: number
  weekly: DailyMinutes[]
}

export interface Dashboard {
  todayTasks: Task[]
  overdueTasks: Task[]
  weekPlans: Plan[]
  inProgress: Task[]
  latestReview: Review | null
  habits: Habit[]
  metrics: Metrics
}

/** 个人资料页 */
export interface Profile {
  id: number
  username: string
  displayName: string
  isAdmin: boolean
  createdAt: string
  totalStudyMinutes: number
  completedTasks: number
  streakDays: number
}

export interface SkillSummary {
  planId: number
  title: string
  subject: string
  progress: number
  startDate: string | null
  targetDate: string | null
  studyMinutes: number
  dayNumber: number
}

export interface TrendPoint {
  month: string
  label: string
  minutes: number
  completedTasks: number
}

export interface HabitStat {
  id: number
  name: string
  color: string | null
  icon: string | null
  done: number
  expected: number
  adherenceRate: number
}

export interface MonthHabit {
  label: string
  done: number
  expected: number
  adherenceRate: number
  habits: HabitStat[]
}

export interface AchievementItem {
  id: number
  name: string
  type: TaskType
  subject: string
  actualMinutes: number | null
  completedAt: string
}

export interface SubjectGroup {
  subject: string
  completedTasks: number
  studyMinutes: number
  items: AchievementItem[]
}

export interface MonthArchive {
  month: string
  label: string
  completedTasks: number
  studyMinutes: number
  subjects: SubjectGroup[]
}

export interface Achievements {
  totalCompletedTasks: number
  totalStudyMinutes: number
  streakDays: number
  currentMonthCompleted: number
  currentMonthStudyMinutes: number
  skills: SkillSummary[]
  trend: TrendPoint[]
  habit: MonthHabit
  months: MonthArchive[]
}

export type ShareType = 'SKILL' | 'RECORD' | 'MONTH'

/** 登录用户自己的分享记录 */
export interface ShareLink {
  id: number
  token: string
  type: ShareType
  title: string
  subject: string
  durationMinutes: number
  shareDate: string
  dayNumber: number | null
  completedTasks: number | null
  streakDays: number
  active: boolean
  createdAt: string
}

/** 公开分享页只读内容 */
export interface PublicShare {
  type: ShareType
  title: string
  subject: string
  durationMinutes: number
  shareDate: string
  dayNumber: number | null
  completedTasks: number | null
  streakDays: number
  createdAt: string
}

/** 统一分页返回：items 为当前页，hasMore 表示是否还有下一页 */
export interface PageResult<T> {
  items: T[]
  page: number
  size: number
  total: number
  hasMore: boolean
}

export type PostStudyStatus = 'ONGOING' | 'COMPLETED'

export interface PostImage {
  id: number | null
  url: string
  contentType: string
}

/** 学习广场帖子 */
export interface PostItem {
  id: number
  authorId: number
  authorName: string
  content: string
  planId: number | null
  planTitle: string | null
  studyStatus: PostStudyStatus | null
  images: PostImage[]
  likeCount: number
  favoriteCount: number
  commentCount: number
  liked: boolean
  favorited: boolean
  status: 'ACTIVE' | 'REMOVED'
  createdAt: string
}

export interface PostCommentItem {
  id: number
  postId: number
  authorId: number
  authorName: string
  content: string
  createdAt: string
}

export interface PostDetail {
  post: PostItem
  comments: PageResult<PostCommentItem>
}

export interface PostInteraction {
  liked: boolean
  favorited: boolean
  likeCount: number
  favoriteCount: number
}
