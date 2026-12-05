/**
 * KnowledgeGraphPage.jsx - 知识点关系图谱页（知识管理板块）
 *
 * 功能:
 *   1. 按学科 + 可选年级/学期读取知识点关系图（节点 = 知识点，边 = 前置/相关）
 *   2. 自绘分层 DAG（轻量 SVG，无第三方图库）：按前置关系计算最长路径分层，
 *      左侧对齐章节顺序、节点按重要程度着色
 *   3. 点节点看详情：列出该知识点的前置/后继关系，可直接删除或补挂新关系
 *   4. 「新增关系」弹窗按章节分组选知识点，保存时后端做自环/跨学科/成环校验
 *   5. 「图谱自检」一次性列出环、跨学科、端点缺失等问题
 *
 * URL: /knowledge/graph（AuthGuard 需要 knowledge:graph:view；编辑需 knowledge:graph:edit）
 * 被谁引用: App.jsx 路由表；MainLayout「知识管理」菜单
 *
 * 数据流:
 *   listSubjects 学科下拉 → getKnowledgeGraph(学科/年级/学期) → 分层布局 → SVG 渲染
 *   保存/删除关系后重新拉图；validateKnowledgeGraph 独立自检
 */

import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  Breadcrumb, Button, Card, Empty, Form, Input, Modal, Select, Space, Spin, Tag, Typography, message, Alert,
} from 'antd';
import {
  PlusOutlined, ReloadOutlined, SafetyCertificateOutlined, DeleteOutlined, ApartmentOutlined,
} from '@ant-design/icons';
import { listSubjects, getKnowledgeGraph, saveKnowledgeEdge, deleteKnowledgeEdge, validateKnowledgeGraph } from '../../api/knowledge';
import { GRADE_OPTIONS } from '../../utils/gradeOptions';
import { usePermission } from '../../utils/usePermission';
import './KnowledgeGraphPage.css';

const { Text, Title } = Typography;

const TERM_OPTIONS = [{ value: '上', label: '上册' }, { value: '下', label: '下册' }];
const STRENGTH_LABEL = { 1: '必须', 2: '建议' };
const ISSUE_LABEL = { cycle: '前置环路', self: '自环', cross_subject: '跨学科', orphan: '端点缺失' };

const NODE_W = 210;
const NODE_H = 42;
const ROW_GAP = 62;

/**
 * 按前置关系做最长路径分层；成环时用迭代次数上限兜底，避免死循环。
 */
function layoutNodes(nodes, edges, availableWidth) {
  const levels = new Map(nodes.map((node) => [node.id, 0]));
  const prereqEdges = edges.filter((edge) => edge.relation !== 'related');
  for (let i = 0; i < nodes.length; i += 1) {
    let changed = false;
    for (const edge of prereqEdges) {
      if (!levels.has(edge.fromId) || !levels.has(edge.toId)) continue;
      const next = levels.get(edge.fromId) + 1;
      if (next > levels.get(edge.toId) && next < nodes.length) {
        levels.set(edge.toId, next);
        changed = true;
      }
    }
    if (!changed) break;
  }
  const columns = new Map();
  nodes.forEach((node) => {
    const level = levels.get(node.id) || 0;
    if (!columns.has(level)) columns.set(level, []);
    columns.get(level).push(node);
  });
  const positions = new Map();
  const levelKeys = [...columns.keys()].sort((a, b) => a - b);
  const usableWidth = Math.max(availableWidth || 0, 760);
  const span = levelKeys.length > 1
    ? Math.max(240, (usableWidth - NODE_W - 80) / (levelKeys.length - 1))
    : 0;
  let maxRows = 1;
  levelKeys.forEach((level) => {
    const list = columns.get(level).sort((a, b) => {
      const chapterCompare = String(a.chapterName || '').localeCompare(String(b.chapterName || ''), 'zh-CN');
      if (chapterCompare !== 0) return chapterCompare;
      const sectionCompare = String(a.sectionName || '').localeCompare(String(b.sectionName || ''), 'zh-CN');
      if (sectionCompare !== 0) return sectionCompare;
      return (a.sort || 0) - (b.sort || 0);
    });
    maxRows = Math.max(maxRows, list.length);
    list.forEach((node, index) => {
      positions.set(node.id, { x: level * span + 40, y: index * ROW_GAP + 40 });
    });
  });
  const width = Math.max(usableWidth, 80 + NODE_W + span * Math.max(0, levelKeys.length - 1));
  const height = Math.max(420, maxRows * ROW_GAP + 80);
  return { positions, width, height };
}

export default function KnowledgeGraphPage() {
  const { can } = usePermission();
  const canEdit = can('knowledge:graph:edit');
  const [subjects, setSubjects] = useState([]);
  const [subjectId, setSubjectId] = useState('');
  const [grade, setGrade] = useState('');
  const [term, setTerm] = useState('');
  const [graph, setGraph] = useState(null);
  const [loading, setLoading] = useState(false);
  const [selectedId, setSelectedId] = useState('');
  const [edgeModalOpen, setEdgeModalOpen] = useState(false);
  const [edgeSaving, setEdgeSaving] = useState(false);
  const [form] = Form.useForm();
  const scrollRef = useRef(null);
  const [canvasWidth, setCanvasWidth] = useState(0);

  useEffect(() => {
    listSubjects()
      .then((res) => {
        const list = res?.data || [];
        setSubjects(list);
        if (!subjectId && list.length) setSubjectId(list[0].id);
      })
      .catch(() => {});
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const loadGraph = useCallback(async () => {
    if (!subjectId) {
      setGraph(null);
      return;
    }
    setLoading(true);
    try {
      const res = await getKnowledgeGraph({ subjectId, grade: grade || undefined, term: term || undefined });
      setGraph(res?.data || null);
      setSelectedId('');
    } catch {
      // request.js 已提示错误
    } finally {
      setLoading(false);
    }
  }, [subjectId, grade, term]);

  useEffect(() => {
    loadGraph();
  }, [loadGraph]);

  const nodes = useMemo(() => graph?.nodes || [], [graph]);
  const edges = useMemo(() => graph?.edges || [], [graph]);
  const nodeMap = useMemo(() => new Map(nodes.map((node) => [node.id, node])), [nodes]);
  const selected = nodeMap.get(selectedId);

  const { positions, width, height } = useMemo(() => layoutNodes(nodes, edges, canvasWidth), [nodes, edges, canvasWidth]);

  useEffect(() => {
    const element = scrollRef.current;
    if (!element) return undefined;
    const observer = new ResizeObserver((entries) => setCanvasWidth(entries[0].contentRect.width));
    observer.observe(element);
    return () => observer.disconnect();
  }, [loading, nodes.length]);

  const nodeGroups = useMemo(() => {
    const groups = new Map();
    nodes.forEach((node) => {
      const key = node.chapterName || '未归属章节';
      if (!groups.has(key)) groups.set(key, []);
      groups.get(key).push(node);
    });
    return [...groups.entries()].map(([label, options]) => ({
      label,
      options: options.map((node) => ({
        value: node.id,
        label: `${node.name}（${node.sectionName || '未归属小节'}）`,
      })),
    }));
  }, [nodes]);

  const incoming = useMemo(() => edges.filter((edge) => edge.toId === selectedId), [edges, selectedId]);
  const outgoing = useMemo(() => edges.filter((edge) => edge.fromId === selectedId), [edges, selectedId]);

  const openEdgeModal = (preset) => {
    form.resetFields();
    form.setFieldsValue({
      relation: 'prereq',
      strength: 1,
      ...preset,
    });
    setEdgeModalOpen(true);
  };

  const handleSaveEdge = async () => {
    try {
      const values = await form.validateFields();
      setEdgeSaving(true);
      await saveKnowledgeEdge(values);
      message.success('关系已保存');
      setEdgeModalOpen(false);
      await loadGraph();
    } catch (error) {
      if (error?.errorFields) return;
      // request.js 已提示后端校验错误（如成环）
    } finally {
      setEdgeSaving(false);
    }
  };

  const handleDeleteEdge = async (edge) => {
    try {
      await deleteKnowledgeEdge(edge.id);
      message.success('关系已删除');
      await loadGraph();
    } catch {
      // 已提示
    }
  };

  const handleValidate = async () => {
    try {
      const res = await validateKnowledgeGraph({ subjectId, grade: grade || undefined, term: term || undefined });
      const result = res?.data;
      if (!result) return;
      if (result.ok) {
        message.success(`自检通过：${result.nodeCount} 个知识点、${result.edgeCount} 条关系`);
        return;
      }
      Modal.warning({
        title: `发现 ${result.issues.length} 个问题`,
        width: 620,
        content: (
          <div className="kg-issue-list">
            {result.issues.map((issue, index) => (
              <div className="kg-issue-item" key={`${issue.type}-${index}`}>
                <Tag color="error">{ISSUE_LABEL[issue.type] || issue.type}</Tag>
                <span>{issue.message}</span>
              </div>
            ))}
          </div>
        ),
      });
    } catch {
      // 已提示
    }
  };

  const renderEdge = (edge) => {
    const from = positions.get(edge.fromId);
    const to = positions.get(edge.toId);
    if (!from || !to) return null;
    const x1 = from.x + NODE_W;
    const y1 = from.y + NODE_H / 2;
    const x2 = to.x;
    const y2 = to.y + NODE_H / 2;
    const isRelated = edge.relation === 'related';
    const hit = selectedId && (edge.fromId === selectedId || edge.toId === selectedId);
    const color = isRelated ? '#8c8c8c' : edge.strength === 2 ? '#4096ff' : '#fa8c16';
    const dx = Math.max(36, Math.abs(x2 - x1) / 2);
    return (
      <path
        key={edge.id}
        d={`M ${x1} ${y1} C ${x1 + dx} ${y1}, ${x2 - dx} ${y2}, ${x2} ${y2}`}
        className={`kg-edge${hit ? ' is-active' : ''}${isRelated ? ' is-related' : ''}`}
        stroke={color}
        strokeDasharray={isRelated ? '6 5' : undefined}
        markerEnd={`url(#kg-arrow-${isRelated ? 'related' : edge.strength === 2 ? 'hint' : 'must'})`}
      />
    );
  };

  return (
    <div className="kg-page">
      <Breadcrumb items={[{ title: '知识管理' }, { title: '知识图谱' }]} />
      <div className="kg-header">
        <div>
          <Title level={4}><ApartmentOutlined /> 知识点关系图谱</Title>
          <Text type="secondary">
            连边方向为「先学前置 → 再学后继」；学员端只提示不拦截。编辑入口仅在本页，教研平台只读展示。
          </Text>
        </div>
        <Space wrap>
          <Select
            value={subjectId}
            onChange={setSubjectId}
            options={subjects.map((item) => ({ value: item.id, label: item.name }))}
            placeholder="选择学科"
            style={{ width: 130 }}
          />
          <Select
            value={grade}
            onChange={setGrade}
            options={[{ value: '', label: '全部年级' }, ...GRADE_OPTIONS]}
            style={{ width: 130 }}
          />
          <Select
            value={term}
            onChange={setTerm}
            options={[{ value: '', label: '全部册别' }, ...TERM_OPTIONS]}
            style={{ width: 120 }}
          />
          <Button icon={<ReloadOutlined />} onClick={loadGraph}>刷新</Button>
          <Button icon={<SafetyCertificateOutlined />} onClick={handleValidate}>图谱自检</Button>
          {canEdit && (
            <Button type="primary" icon={<PlusOutlined />} onClick={() => openEdgeModal()}>新增关系</Button>
          )}
        </Space>
      </div>

      {!subjectId ? (
        <Card><Empty description="请选择学科" /></Card>
      ) : loading ? (
        <Card><div className="kg-loading"><Spin /></div></Card>
      ) : nodes.length === 0 ? (
        <Card><Empty description="该范围暂无知识点，请先在知识点管理中录入" /></Card>
      ) : (
        <div className="kg-body">
          <Card className="kg-canvas-card" styles={{ body: { padding: 0 } }}>
            <div className="kg-canvas-scroll" ref={scrollRef}>
              <svg width={width} height={height} className="kg-svg" role="img" aria-label="知识点关系图">
                <defs>
                  <marker id="kg-arrow-must" markerWidth="10" markerHeight="10" refX="8" refY="3" orient="auto">
                    <path d="M0,0 L8,3 L0,6 Z" fill="#fa8c16" />
                  </marker>
                  <marker id="kg-arrow-hint" markerWidth="10" markerHeight="10" refX="8" refY="3" orient="auto">
                    <path d="M0,0 L8,3 L0,6 Z" fill="#4096ff" />
                  </marker>
                  <marker id="kg-arrow-related" markerWidth="10" markerHeight="10" refX="8" refY="3" orient="auto">
                    <path d="M0,0 L8,3 L0,6 Z" fill="#8c8c8c" />
                  </marker>
                </defs>
                <g>{edges.map(renderEdge)}</g>
                <g>
                  {nodes.map((node) => {
                    const pos = positions.get(node.id);
                    if (!pos) return null;
                    const active = node.id === selectedId;
                    return (
                      <g
                        key={node.id}
                        className={`kg-node is-${node.importance || 'normal'}${active ? ' is-active' : ''}`}
                        transform={`translate(${pos.x}, ${pos.y})`}
                        onClick={() => setSelectedId(node.id)}
                        role="button"
                        tabIndex={0}
                        onKeyDown={(event) => {
                          if (event.key === 'Enter' || event.key === ' ') setSelectedId(node.id);
                        }}
                      >
                        <title>{`${node.name}\n${node.chapterName || ''} / ${node.sectionName || ''}`}</title>
                        <rect width={NODE_W} height={NODE_H} rx={10} />
                        <text x={12} y={17} className="kg-node-name">{node.name}</text>
                        <text x={12} y={32} className="kg-node-sub">
                          {(node.sectionName || '').slice(0, 14)}
                        </text>
                      </g>
                    );
                  })}
                </g>
              </svg>
            </div>
            <div className="kg-legend">
              <span><i className="kg-dot is-key" />重点</span>
              <span><i className="kg-dot is-minor" />次重点</span>
              <span><i className="kg-dot is-normal" />一般</span>
              <span><i className="kg-line is-must" />必须前置</span>
              <span><i className="kg-line is-hint" />建议前置</span>
              <span><i className="kg-line is-related" />相关</span>
            </div>
          </Card>

          <Card className="kg-side-card" title={selected ? selected.name : '关系详情'}>
            {!selected ? (
              <Alert type="info" showIcon message="点击左侧知识点查看前置/后继关系" />
            ) : (
              <div className="kg-side">
                <div className="kg-side-meta">
                  <div><Text type="secondary">章节</Text><div>{selected.chapterName || '—'}</div></div>
                  <div><Text type="secondary">小节</Text><div>{selected.sectionName || '—'}</div></div>
                  <div>
                    <Text type="secondary">年级 / 册别</Text>
                    <div>{[selected.grade, selected.term].filter(Boolean).join(' · ') || '—'}</div>
                  </div>
                </div>

                <div className="kg-side-section">
                  <div className="kg-side-title">前置（先学这些）<Tag>{incoming.length}</Tag></div>
                  {incoming.length === 0 ? <Text type="secondary">暂无前置</Text> : incoming.map((edge) => (
                    <div className="kg-side-item" key={edge.id}>
                      <span>{nodeMap.get(edge.fromId)?.name || edge.fromId}</span>
                      <Space size={4}>
                        <Tag color={edge.strength === 2 ? 'blue' : 'orange'}>{STRENGTH_LABEL[edge.strength]}</Tag>
                        {canEdit && (
                          <Button type="text" size="small" danger icon={<DeleteOutlined />} onClick={() => handleDeleteEdge(edge)} />
                        )}
                      </Space>
                    </div>
                  ))}
                </div>

                <div className="kg-side-section">
                  <div className="kg-side-title">后继（学完再学）<Tag>{outgoing.length}</Tag></div>
                  {outgoing.length === 0 ? <Text type="secondary">暂无后继</Text> : outgoing.map((edge) => (
                    <div className="kg-side-item" key={edge.id}>
                      <span>{nodeMap.get(edge.toId)?.name || edge.toId}</span>
                      <Space size={4}>
                        <Tag color={edge.relation === 'related' ? 'default' : edge.strength === 2 ? 'blue' : 'orange'}>
                          {edge.relation === 'related' ? '相关' : STRENGTH_LABEL[edge.strength]}
                        </Tag>
                        {canEdit && (
                          <Button type="text" size="small" danger icon={<DeleteOutlined />} onClick={() => handleDeleteEdge(edge)} />
                        )}
                      </Space>
                    </div>
                  ))}
                </div>

                {canEdit && (
                  <Space wrap>
                    <Button size="small" onClick={() => openEdgeModal({ toId: selected.id })}>加为某点的前置</Button>
                    <Button size="small" onClick={() => openEdgeModal({ fromId: selected.id })}>给它加后继</Button>
                  </Space>
                )}
              </div>
            )}
          </Card>
        </div>
      )}

      <Modal
        title="新增知识点关系"
        open={edgeModalOpen}
        onCancel={() => setEdgeModalOpen(false)}
        onOk={handleSaveEdge}
        confirmLoading={edgeSaving}
        okText="保存"
        destroyOnHidden
      >
        <Form form={form} layout="vertical">
          <Form.Item name="fromId" label="前置知识点（先学）" rules={[{ required: true, message: '请选择前置知识点' }]}>
            <Select showSearch placeholder="按章节搜索知识点" options={nodeGroups} optionFilterProp="label" />
          </Form.Item>
          <Form.Item name="toId" label="后继知识点（后学）" rules={[{ required: true, message: '请选择后继知识点' }]}>
            <Select showSearch placeholder="按章节搜索知识点" options={nodeGroups} optionFilterProp="label" />
          </Form.Item>
          <Space size="large">
            <Form.Item name="relation" label="关系类型">
              <Select
                style={{ width: 140 }}
                options={[{ value: 'prereq', label: '前置' }, { value: 'related', label: '相关' }]}
              />
            </Form.Item>
            <Form.Item name="strength" label="强度">
              <Select
                style={{ width: 140 }}
                options={[{ value: 1, label: '必须掌握' }, { value: 2, label: '建议了解' }]}
              />
            </Form.Item>
          </Space>
          <Form.Item name="note" label="备注（选填）">
            <Input.TextArea rows={2} maxLength={120} showCount placeholder="例如：先会进位加法再学连加" />
          </Form.Item>
        </Form>
        <Text type="secondary">
          保存时会校验自环、跨学科与前置环路；成环会拒绝保存并提示环路路径。
        </Text>
      </Modal>
    </div>
  );
}
