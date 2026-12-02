import { toDataURL } from 'qrcode'
import type { ShareType } from '../api/types'

export interface ShareCardContent {
  type: ShareType
  title: string
  subject: string
  durationMinutes: number
  shareDate: string
  dayNumber?: number | null
  completedTasks?: number | null
  streakDays: number
}

const CARD_WIDTH = 900
const CARD_HEIGHT = 1200

const typeLabels: Record<ShareType, string> = {
  SKILL: '正在学习',
  RECORD: '学习记录',
  MONTH: '月度汇总',
}

const durationLabels: Record<ShareType, string> = {
  SKILL: '累计学习时长',
  RECORD: '本次学习时长',
  MONTH: '本月学习时长',
}

const dateLabels: Record<ShareType, string> = {
  SKILL: '开始日期',
  RECORD: '完成日期',
  MONTH: '统计月份',
}

export function buildShareUrl(token: string): string {
  // 真路由：公开分享页地址为 /share/<token>，刷新与扫码都直接可用
  return `${window.location.origin}/share/${token}`
}

export function formatDuration(minutes: number): string {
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

export async function drawShareCard(
  canvas: HTMLCanvasElement,
  data: ShareCardContent,
  shareUrl: string,
) {
  canvas.width = CARD_WIDTH
  canvas.height = CARD_HEIGHT
  const ctx = canvas.getContext('2d')
  if (!ctx) {
    throw new Error('当前浏览器不支持 Canvas')
  }

  drawBackground(ctx)
  drawGlassPanel(ctx)
  drawHeader(ctx, data)
  drawTitle(ctx, data.title)
  drawSubject(ctx, data.subject)
  drawDuration(ctx, data)
  drawFacts(ctx, data)
  await drawQr(ctx, shareUrl)
  drawFooter(ctx)
}

export function downloadShareCard(canvas: HTMLCanvasElement, filename: string) {
  canvas.toBlob((blob) => {
    if (!blob) {
      return
    }
    const url = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = filename
    link.click()
    URL.revokeObjectURL(url)
  }, 'image/png')
}

function drawBackground(ctx: CanvasRenderingContext2D) {
  ctx.fillStyle = '#070b18'
  ctx.fillRect(0, 0, CARD_WIDTH, CARD_HEIGHT)

  const glows: [number, number, number, string][] = [
    [110, 80, 520, 'rgba(99, 102, 241, 0.55)'],
    [790, 120, 460, 'rgba(34, 211, 238, 0.32)'],
    [520, 1080, 600, 'rgba(139, 92, 246, 0.36)'],
  ]
  for (const [x, y, radius, color] of glows) {
    const gradient = ctx.createRadialGradient(x, y, 0, x, y, radius)
    gradient.addColorStop(0, color)
    gradient.addColorStop(1, 'rgba(7, 11, 24, 0)')
    ctx.fillStyle = gradient
    ctx.fillRect(0, 0, CARD_WIDTH, CARD_HEIGHT)
  }

  ctx.fillStyle = 'rgba(255, 255, 255, 0.1)'
  for (let x = 30; x < CARD_WIDTH; x += 32) {
    for (let y = 30; y < CARD_HEIGHT; y += 32) {
      ctx.beginPath()
      ctx.arc(x, y, 1.1, 0, Math.PI * 2)
      ctx.fill()
    }
  }
}

function drawGlassPanel(ctx: CanvasRenderingContext2D) {
  ctx.save()
  ctx.shadowColor = 'rgba(2, 6, 23, 0.65)'
  ctx.shadowBlur = 60
  ctx.shadowOffsetY = 30
  roundedRect(ctx, 54, 54, CARD_WIDTH - 108, CARD_HEIGHT - 108, 44)
  const glass = ctx.createLinearGradient(54, 54, CARD_WIDTH - 54, CARD_HEIGHT - 54)
  glass.addColorStop(0, 'rgba(255, 255, 255, 0.13)')
  glass.addColorStop(0.55, 'rgba(255, 255, 255, 0.05)')
  glass.addColorStop(1, 'rgba(12, 18, 38, 0.58)')
  ctx.fillStyle = glass
  ctx.fill()
  ctx.restore()

  roundedRect(ctx, 54, 54, CARD_WIDTH - 108, CARD_HEIGHT - 108, 44)
  ctx.strokeStyle = 'rgba(255, 255, 255, 0.2)'
  ctx.lineWidth = 2
  ctx.stroke()

  const topLight = ctx.createLinearGradient(120, 0, CARD_WIDTH - 120, 0)
  topLight.addColorStop(0, 'rgba(165, 243, 252, 0)')
  topLight.addColorStop(0.5, 'rgba(165, 243, 252, 0.8)')
  topLight.addColorStop(1, 'rgba(165, 243, 252, 0)')
  ctx.fillStyle = topLight
  ctx.fillRect(130, 55, CARD_WIDTH - 260, 2)
}

function drawHeader(ctx: CanvasRenderingContext2D, data: ShareCardContent) {
  ctx.save()
  ctx.font = '600 22px "JetBrains Mono", Consolas, monospace'
  ctx.fillStyle = '#8fe9f5'
  ctx.textAlign = 'left'
  ctx.fillText('STUDY ACHIEVEMENT · 学习成果', 108, 132)
  ctx.restore()

  const label = typeLabels[data.type]
  ctx.font = '600 22px "Segoe UI", "Microsoft YaHei", sans-serif'
  const width = ctx.measureText(label).width + 46
  roundedRect(ctx, CARD_WIDTH - 108 - width, 96, width, 50, 25)
  ctx.fillStyle = 'rgba(34, 211, 238, 0.13)'
  ctx.fill()
  ctx.strokeStyle = 'rgba(34, 211, 238, 0.35)'
  ctx.lineWidth = 1.5
  ctx.stroke()
  ctx.fillStyle = '#a5f3fc'
  ctx.textAlign = 'center'
  ctx.fillText(label, CARD_WIDTH - 108 - width / 2, 129)
  ctx.textAlign = 'left'
}

function drawTitle(ctx: CanvasRenderingContext2D, title: string) {
  ctx.font = '700 58px "Segoe UI", "PingFang SC", "Microsoft YaHei", sans-serif'
  ctx.fillStyle = '#f3f6ff'
  ctx.textAlign = 'left'
  const lines = wrapText(ctx, title, 684, 2)
  let y = 266
  for (const line of lines) {
    ctx.fillText(line, 108, y)
    y += 76
  }
}

function drawSubject(ctx: CanvasRenderingContext2D, subject: string) {
  ctx.font = '500 24px "Segoe UI", "Microsoft YaHei", sans-serif'
  const width = ctx.measureText(subject).width + 44
  roundedRect(ctx, 108, 392, width, 48, 24)
  ctx.fillStyle = 'rgba(255, 255, 255, 0.07)'
  ctx.fill()
  ctx.strokeStyle = 'rgba(255, 255, 255, 0.14)'
  ctx.lineWidth = 1.5
  ctx.stroke()
  ctx.fillStyle = '#c7d2fe'
  ctx.fillText(subject, 130, 424)
}

function drawDuration(ctx: CanvasRenderingContext2D, data: ShareCardContent) {
  ctx.font = '600 24px "Segoe UI", "Microsoft YaHei", sans-serif'
  ctx.fillStyle = '#a7b3d1'
  ctx.fillText(durationLabels[data.type], 108, 536)

  const text = formatDuration(data.durationMinutes)
  ctx.font = '700 88px "Segoe UI", "PingFang SC", "Microsoft YaHei", sans-serif'
  const gradient = ctx.createLinearGradient(108, 560, 780, 620)
  gradient.addColorStop(0, '#ffffff')
  gradient.addColorStop(0.55, '#a5f3fc')
  gradient.addColorStop(1, '#c7d2fe')
  ctx.fillStyle = gradient
  ctx.fillText(text, 108, 648)

  const line = ctx.createLinearGradient(108, 0, 790, 0)
  line.addColorStop(0, 'rgba(165, 243, 252, 0.55)')
  line.addColorStop(1, 'rgba(255, 255, 255, 0.04)')
  ctx.fillStyle = line
  ctx.fillRect(108, 706, 682, 2)
}

function drawFacts(ctx: CanvasRenderingContext2D, data: ShareCardContent) {
  const facts: { label: string; value: string }[] = [
    { label: dateLabels[data.type], value: data.shareDate || '—' },
    { label: '连续学习', value: `${data.streakDays || 0} 天` },
  ]
  if (data.type === 'SKILL' && data.dayNumber) {
    facts.push({ label: '学习进度', value: `第 ${data.dayNumber} 天` })
  }
  if (data.type === 'MONTH' && data.completedTasks != null) {
    facts.push({ label: '完成任务', value: `${data.completedTasks} 个` })
  }

  let x = 108
  for (const fact of facts) {
    ctx.font = '500 20px "Segoe UI", "Microsoft YaHei", sans-serif'
    ctx.fillStyle = '#8f9cbd'
    ctx.fillText(fact.label, x, 770)
    ctx.font = '600 30px "Segoe UI", "PingFang SC", "Microsoft YaHei", sans-serif'
    ctx.fillStyle = '#f3f6ff'
    ctx.fillText(fact.value, x, 814)
    x += 220
  }
}

async function drawQr(ctx: CanvasRenderingContext2D, shareUrl: string) {
  const qrDataUrl = await toDataURL(shareUrl, {
    margin: 1,
    width: 420,
    errorCorrectionLevel: 'M',
    color: { dark: '#0b1224', light: '#ffffff' },
  })
  const image = await loadImage(qrDataUrl)

  const qrSize = 204
  const qrX = CARD_WIDTH - 108 - qrSize
  const qrY = 874
  roundedRect(ctx, qrX - 14, qrY - 14, qrSize + 28, qrSize + 28, 22)
  ctx.fillStyle = '#ffffff'
  ctx.fill()
  ctx.drawImage(image, qrX, qrY, qrSize, qrSize)

  ctx.font = '600 26px "Segoe UI", "Microsoft YaHei", sans-serif'
  ctx.fillStyle = '#dffbff'
  ctx.fillText('扫码查看分享页', 108, 940)
  ctx.font = '400 19px "Segoe UI", "Microsoft YaHei", sans-serif'
  ctx.fillStyle = '#8f9cbd'
  ctx.fillText('公开只读 · 可随时关闭', 108, 978)
  ctx.fillText('只展示这一条学习成果', 108, 1010)
}

function drawFooter(ctx: CanvasRenderingContext2D) {
  ctx.font = '500 20px "Segoe UI", "Microsoft YaHei", sans-serif'
  ctx.fillStyle = '#7f8cae'
  ctx.fillText('个人学习工作台 · 学习 · 成长 · 复盘', 108, 1104)
}

function wrapText(ctx: CanvasRenderingContext2D, text: string, maxWidth: number, maxLines: number): string[] {
  const chars = Array.from(text || '')
  const lines: string[] = []
  let current = ''
  let truncated = false
  for (let index = 0; index < chars.length; index++) {
    const candidate = current + chars[index]
    if (ctx.measureText(candidate).width > maxWidth && current) {
      lines.push(current)
      current = chars[index]
      if (lines.length === maxLines) {
        truncated = index < chars.length - 1
        current = ''
        break
      }
    } else {
      current = candidate
    }
  }
  if (current && lines.length < maxLines) {
    lines.push(current)
  }
  if (truncated && lines.length) {
    let last = lines[lines.length - 1]
    while (last.length > 1 && ctx.measureText(`${last}…`).width > maxWidth) {
      last = last.slice(0, -1)
    }
    lines[lines.length - 1] = `${last}…`
  }
  return lines
}

function roundedRect(ctx: CanvasRenderingContext2D, x: number, y: number, w: number, h: number, r: number) {
  const radius = Math.min(r, w / 2, h / 2)
  ctx.beginPath()
  ctx.moveTo(x + radius, y)
  ctx.lineTo(x + w - radius, y)
  ctx.quadraticCurveTo(x + w, y, x + w, y + radius)
  ctx.lineTo(x + w, y + h - radius)
  ctx.quadraticCurveTo(x + w, y + h, x + w - radius, y + h)
  ctx.lineTo(x + radius, y + h)
  ctx.quadraticCurveTo(x, y + h, x, y + h - radius)
  ctx.lineTo(x, y + radius)
  ctx.quadraticCurveTo(x, y, x + radius, y)
  ctx.closePath()
}

function loadImage(src: string): Promise<HTMLImageElement> {
  return new Promise((resolve, reject) => {
    const image = new Image()
    image.onload = () => resolve(image)
    image.onerror = () => reject(new Error('二维码生成失败'))
    image.src = src
  })
}
