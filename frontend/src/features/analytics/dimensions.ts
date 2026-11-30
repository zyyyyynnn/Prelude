import type { AnalyticsRadarResponse, AnalyticsTrendPoint } from './types'

export const DIMENSIONS = [
  { key: 'technical', label: '技术能力' },
  { key: 'expression', label: '表达清晰度' },
  { key: 'logic', label: '逻辑思维' },
] as const

export type DimensionKey = (typeof DIMENSIONS)[number]['key']

export const DIMENSION_SCALE = 10

export function radarValue(radar: AnalyticsRadarResponse, key: DimensionKey): number {
  return radar[key]
}

export function trendValue(point: AnalyticsTrendPoint, key: DimensionKey): number {
  return point[key]
}
