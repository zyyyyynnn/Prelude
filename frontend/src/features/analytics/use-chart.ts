import { useEffect, useRef } from 'react'
import * as echarts from 'echarts/core'

export function useChart(createOption: () => echarts.EChartsCoreOption, dependency: unknown) {
  const element = useRef<HTMLDivElement>(null)
  const createOptionRef = useRef(createOption)
  const chartRef = useRef<echarts.ECharts | null>(null)

  useEffect(() => {
    createOptionRef.current = createOption
  }, [createOption])

  useEffect(() => {
    if (!element.current) return
    const chart = echarts.init(element.current)
    chartRef.current = chart
    const render = () => {
      chart.setOption(createOptionRef.current(), true)
      chart.resize()
    }
    render()
    const observer = new ResizeObserver(() => chart.resize())
    observer.observe(element.current)
    window.addEventListener('prelude-theme-change', render)
    return () => {
      window.removeEventListener('prelude-theme-change', render)
      observer.disconnect()
      chart.dispose()
      chartRef.current = null
    }
  }, [])

  useEffect(() => {
    chartRef.current?.setOption(createOptionRef.current(), true)
  }, [dependency])
  return element
}
