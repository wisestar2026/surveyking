import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { Alert, Card, Empty, Select, Space, Spin, Tag, Typography } from 'antd'
import { ApartmentOutlined } from '@ant-design/icons'
import { fetchGraphSubjects, fetchKnowledgeGraph } from '../api/graph'

const { Text, Title } = Typography

const TERM_OPTIONS = [
  { value: '', label: '全部册别' },
  { value: '上', label: '上册' },
  { value: '下', label: '下册' },
]
const GRADE_OPTIONS = [
  { value: '', label: '全部年级' },
  { value: '三年级', label: '三年级' },
  { value: '四年级', label: '四年级' },
  { value: '五年级', label: '五年级' },
  { value: '六年级', label: '六年级' },
  { value: '七年级', label: '七年级' },
  { value: '八年级', label: '八年级' },
  { value: '九年级', label: '九年级' },
]

const NODE_W = 210
const NODE_H = 42
const ROW_GAP = 62

function layoutNodes(nodes, edges, availableWidth) {
  const levels = new Map(nodes.map((node) => [node.id, 0]))
  const prereqEdges = edges.filter((edge) => edge.relation !== 'related')
  for (let i = 0; i < nodes.length; i += 1) {
    let changed = false
    for (const edge of prereqEdges) {
      if (!levels.has(edge.fromId) || !levels.has(edge.toId)) continue
      const next = levels.get(edge.fromId) + 1
      if (next > levels.get(edge.toId) && next < nodes.length) {
        levels.set(edge.toId, next)
        changed = true
      }
    }
    if (!changed) break
  }
  const columns = new Map()
  nodes.forEach((node) => {
    const level = levels.get(node.id) || 0
    if (!columns.has(level)) columns.set(level, [])
    columns.get(level).push(node)
  })
  const positions = new Map()
  const levelKeys = [...columns.keys()].sort((a, b) => a - b)
  const usableWidth = Math.max(availableWidth || 0, 760)
  const span = levelKeys.length > 1
    ? Math.max(240, (usableWidth - NODE_W - 80) / (levelKeys.length - 1))
    : 0
  let maxRows = 1
  levelKeys.forEach((level) => {
    const list = columns.get(level).sort((a, b) => {
      const chapter = String(a.chapterName || '').localeCompare(String(b.chapterName || ''), 'zh-CN')
      if (chapter !== 0) return chapter
      return (a.sort || 0) - (b.sort || 0)
    })
    maxRows = Math.max(maxRows, list.length)
    list.forEach((node, index) => {
      positions.set(node.id, { x: level * span + 40, y: index * ROW_GAP + 40 })
    })
  })
  return {
    positions,
    width: Math.max(usableWidth, 80 + NODE_W + span * Math.max(0, levelKeys.length - 1)),
    height: Math.max(420, maxRows * ROW_GAP + 80),
  }
}

export default function KnowledgeGraphPage() {
  const [subjects, setSubjects] = useState([])
  const [subjectId, setSubjectId] = useState('')
  const [grade, setGrade] = useState('')
  const [term, setTerm] = useState('')
  const [graph, setGraph] = useState(null)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')
  const [selectedId, setSelectedId] = useState('')
  const scrollRef = useRef(null)
  const [canvasWidth, setCanvasWidth] = useState(0)

  useEffect(() => {
    fetchGraphSubjects()
      .then((list) => {
        setSubjects(list || [])
        if (list?.length) setSubjectId(list[0].id)
      })
      .catch((err) => setError(err.message || '学科加载失败'))
  }, [])

  const loadGraph = useCallback(async () => {
    if (!subjectId) return
    setLoading(true)
    setError('')
    try {
      const data = await fetchKnowledgeGraph({
        subjectId,
        grade: grade || undefined,
        term: term || undefined,
      })
      setGraph(data || null)
      setSelectedId('')
    } catch (err) {
      setGraph(null)
      setError(err.message || '图谱加载失败')
    } finally {
      setLoading(false)
    }
  }, [subjectId, grade, term])

  useEffect(() => {
    loadGraph()
  }, [loadGraph])

  const nodes = graph?.nodes || []
  const edges = graph?.edges || []
  const nodeMap = useMemo(() => new Map(nodes.map((node) => [node.id, node])), [nodes])
  const { positions, width, height } = useMemo(
    () => layoutNodes(nodes, edges, canvasWidth),
    [nodes, edges, canvasWidth],
  )

  useEffect(() => {
    const element = scrollRef.current
    if (!element) return undefined
    const observer = new ResizeObserver((entries) => setCanvasWidth(entries[0].contentRect.width))
    observer.observe(element)
    return () => observer.disconnect()
  }, [loading, nodes.length])
  const selected = nodeMap.get(selectedId)
  const incoming = useMemo(() => edges.filter((edge) => edge.toId === selectedId), [edges, selectedId])
  const outgoing = useMemo(() => edges.filter((edge) => edge.fromId === selectedId), [edges, selectedId])

  return (
    <div className="graph-page">
      <div className="graph-header">
        <div>
          <Title level={4}><ApartmentOutlined /> 知识点关系图谱</Title>
          <Text type="secondary">读取 AI 自习室知识管理的前置关系，只读展示；编辑请在主站后台「知识管理 → 知识图谱」维护。</Text>
        </div>
        <Space wrap>
          <Select
            value={subjectId}
            onChange={setSubjectId}
            options={subjects.map((item) => ({ value: item.id, label: item.name }))}
            placeholder="选择学科"
            style={{ width: 130 }}
          />
          <Select value={grade} onChange={setGrade} options={GRADE_OPTIONS} style={{ width: 130 }} />
          <Select value={term} onChange={setTerm} options={TERM_OPTIONS} style={{ width: 120 }} />
        </Space>
      </div>

      {error && <Alert type="warning" showIcon message={error} />}
      {!subjectId ? (
        <Card><Empty description="暂无可用学科" /></Card>
      ) : loading ? (
        <Card><div className="graph-loading"><Spin /></div></Card>
      ) : nodes.length === 0 ? (
        <Card><Empty description="该范围暂无知识点" /></Card>
      ) : (
        <div className="graph-body">
          <Card className="graph-canvas-card" styles={{ body: { padding: 0 } }}>
            <div className="graph-canvas-scroll" ref={scrollRef}>
              <svg width={width} height={height} className="graph-svg" role="img" aria-label="知识点关系图">
                <defs>
                  <marker id="rg-arrow-must" markerWidth="10" markerHeight="10" refX="8" refY="3" orient="auto">
                    <path d="M0,0 L8,3 L0,6 Z" fill="#fa8c16" />
                  </marker>
                  <marker id="rg-arrow-hint" markerWidth="10" markerHeight="10" refX="8" refY="3" orient="auto">
                    <path d="M0,0 L8,3 L0,6 Z" fill="#4096ff" />
                  </marker>
                  <marker id="rg-arrow-related" markerWidth="10" markerHeight="10" refX="8" refY="3" orient="auto">
                    <path d="M0,0 L8,3 L0,6 Z" fill="#8c8c8c" />
                  </marker>
                </defs>
                <g>
                  {edges.map((edge) => {
                    const from = positions.get(edge.fromId)
                    const to = positions.get(edge.toId)
                    if (!from || !to) return null
                    const x1 = from.x + NODE_W
                    const y1 = from.y + NODE_H / 2
                    const x2 = to.x
                    const y2 = to.y + NODE_H / 2
                    const related = edge.relation === 'related'
                    const dx = Math.max(36, Math.abs(x2 - x1) / 2)
                    return (
                      <path
                        key={edge.id}
                        d={`M ${x1} ${y1} C ${x1 + dx} ${y1}, ${x2 - dx} ${y2}, ${x2} ${y2}`}
                        className="graph-edge"
                        stroke={related ? '#8c8c8c' : edge.strength === 2 ? '#4096ff' : '#fa8c16'}
                        strokeDasharray={related ? '6 5' : undefined}
                        markerEnd={`url(#rg-arrow-${related ? 'related' : edge.strength === 2 ? 'hint' : 'must'})`}
                      />
                    )
                  })}
                </g>
                <g>
                  {nodes.map((node) => {
                    const pos = positions.get(node.id)
                    if (!pos) return null
                    return (
                      <g
                        key={node.id}
                        className={`graph-node is-${node.importance || 'normal'}${node.id === selectedId ? ' is-active' : ''}`}
                        transform={`translate(${pos.x}, ${pos.y})`}
                        onClick={() => setSelectedId(node.id)}
                        role="button"
                        tabIndex={0}
                        onKeyDown={(event) => {
                          if (event.key === 'Enter' || event.key === ' ') setSelectedId(node.id)
                        }}
                      >
                        <title>{`${node.name}\n${node.chapterName || ''} / ${node.sectionName || ''}`}</title>
                        <rect width={NODE_W} height={NODE_H} rx={10} />
                        <text x={12} y={17} className="graph-node-name">{node.name}</text>
                        <text x={12} y={32} className="graph-node-sub">{(node.sectionName || '').slice(0, 14)}</text>
                      </g>
                    )
                  })}
                </g>
              </svg>
            </div>
            <div className="graph-legend">
              <span><i className="graph-dot is-key" />重点</span>
              <span><i className="graph-dot is-minor" />次重点</span>
              <span><i className="graph-dot is-normal" />一般</span>
              <span><i className="graph-line is-must" />必须前置</span>
              <span><i className="graph-line is-hint" />建议前置</span>
              <span><i className="graph-line is-related" />相关</span>
            </div>
          </Card>

          <Card className="graph-side-card" title={selected ? selected.name : '关系详情'}>
            {!selected ? (
              <Alert type="info" showIcon message="点击左侧知识点查看前置/后继关系" />
            ) : (
              <div className="graph-side">
                <div className="graph-side-meta">
                  <div><Text type="secondary">章节</Text><div>{selected.chapterName || '—'}</div></div>
                  <div><Text type="secondary">小节</Text><div>{selected.sectionName || '—'}</div></div>
                  <div>
                    <Text type="secondary">年级 / 册别</Text>
                    <div>{[selected.grade, selected.term].filter(Boolean).join(' · ') || '—'}</div>
                  </div>
                </div>
                <div>
                  <div className="graph-side-title">前置（先学这些）<Tag>{incoming.length}</Tag></div>
                  {incoming.length === 0 ? <Text type="secondary">暂无前置</Text> : incoming.map((edge) => (
                    <div className="graph-side-item" key={edge.id}>
                      <span>{nodeMap.get(edge.fromId)?.name || edge.fromId}</span>
                      <Tag color={edge.strength === 2 ? 'blue' : 'orange'}>{edge.strength === 2 ? '建议' : '必须'}</Tag>
                    </div>
                  ))}
                </div>
                <div>
                  <div className="graph-side-title">后继（学完再学）<Tag>{outgoing.length}</Tag></div>
                  {outgoing.length === 0 ? <Text type="secondary">暂无后继</Text> : outgoing.map((edge) => (
                    <div className="graph-side-item" key={edge.id}>
                      <span>{nodeMap.get(edge.toId)?.name || edge.toId}</span>
                      <Tag color={edge.relation === 'related' ? 'default' : edge.strength === 2 ? 'blue' : 'orange'}>
                        {edge.relation === 'related' ? '相关' : edge.strength === 2 ? '建议' : '必须'}
                      </Tag>
                    </div>
                  ))}
                </div>
              </div>
            )}
          </Card>
        </div>
      )}
    </div>
  )
}
