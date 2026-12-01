/**
 * WrongBookPanel.jsx - 学员错题本内容面板（可复用）
 *
 * 功能:
 *   1. 顶部统计区：知识点错题环形图 + 按知识点错题数据 + 按错题类型错题数据
 *   2. 页签「知识点错题」（章节 / 小节 / 错题卡片三栏）与「错误类型错题」（按题型分组卡片）
 *   3. 错题卡片：知识点、错误次数、题目、我的答案（最近一次）+ 消灭错题
 *      （正确答案不在错题界面展示，避免孩子直接记答案；判题时由做题弹层给出）
 *   4. 页内弹层消灭错题 / 消灭知识点（整组全对才移除，不跳转学习页）
 *
 * 被谁引用:
 *   - WrongBookPage.jsx（独立路由 /student/wrong）
 *   - KnowledgePage.jsx（知识点详情 ?tab=wrong）
 */

import { useEffect, useState, useCallback, useMemo } from 'react';
import { Tabs, Button, Tag } from 'antd';
import { AimOutlined, BulbOutlined, CheckCircleOutlined } from '@ant-design/icons';
import { listWrongQuestions } from '../../api/practice';
import WrongDrillModal from '../../pages/student/WrongDrillModal';
import {
  typeLabel, formatTime, groupByKnowledgePoint, groupByChapter, groupBySection,
  filterBySection, buildWrongStats,
} from '../../utils/wrongBook';
import { WrongStats } from './WrongBookCharts';
import '../../pages/student/WrongBookPage.css';

/** 错题卡片 */
function WrongCard({ item, onEliminate }) {
  const canEliminate = Boolean(item.questionId);
  return (
    <div className="wrong-card-item">
      <div className="wrong-card-head">
        <Tag color="blue" bordered={false}>{typeLabel(item.questionType)}</Tag>
        {item.repoName && <span className="wrong-repo">{item.repoName}</span>}
        <span className="wrong-kp"><BulbOutlined /> {item.knowledgePointName || '未归知识点'}</span>
      </div>
      <div className="wrong-question">{item.questionTitle || '（无题干）'}</div>
      <div className="wrong-ans wrong-ans-mine">我的答案：{item.lastAnswer || '—'}</div>
      <div className="wrong-card-foot">
        <span className="wrong-meta">错误 {item.wrongCount ?? 0} 次 · 最后错误 {formatTime(item.lastWrongTime)}</span>
        <Button
          type="primary"
          disabled={!canEliminate}
          onClick={() => onEliminate(item)}
        >
          <AimOutlined /> 消灭错题
        </Button>
      </div>
    </div>
  );
}

/** 知识点页签：章节 / 小节 / 卡片 三栏 */
function KnowledgeTab({ list, onEliminateSingle, onEliminateKp }) {
  const chapters = useMemo(() => groupByChapter(list), [list]);
  const [chapterId, setChapterId] = useState(chapters[0]?.id ?? '');
  const sections = useMemo(() => groupBySection(list, chapterId), [list, chapterId]);
  const [sectionId, setSectionId] = useState(sections[0]?.id ?? '');

  // 章节变化时收敛小节选择
  useEffect(() => {
    if (!chapters.some((c) => c.id === chapterId)) {
      setChapterId(chapters[0]?.id ?? '');
    }
  }, [chapters, chapterId]);
  useEffect(() => {
    if (!sections.some((s) => s.id === sectionId)) {
      setSectionId(sections[0]?.id ?? '');
    }
  }, [sections, sectionId]);

  const items = useMemo(() => filterBySection(list, chapterId, sectionId), [list, chapterId, sectionId]);
  const kpGroups = useMemo(() => groupByKnowledgePoint(items), [items]);

  return (
    <div className="wrong-columns">
      <div className="wrong-col wrong-col-chapter">
        <div className="wrong-col-title">错题章节</div>
        <div className="wrong-col-scroll">
          {chapters.map((c) => (
            <button
              key={c.id || 'none'}
              type="button"
              className={`wrong-col-item ${c.id === chapterId ? 'active' : ''}`}
              onClick={() => setChapterId(c.id)}
            >
              <span className="wrong-col-name" title={c.name}>{c.name}</span>
              <span className="wrong-col-count">{c.count}</span>
            </button>
          ))}
        </div>
      </div>

      <div className="wrong-col wrong-col-section">
        <div className="wrong-col-title">错题小节</div>
        <div className="wrong-col-scroll">
          {sections.map((s) => (
            <button
              key={s.id || 'none'}
              type="button"
              className={`wrong-col-item ${s.id === sectionId ? 'active' : ''}`}
              onClick={() => setSectionId(s.id)}
            >
              <span className="wrong-col-name" title={s.name}>{s.name}</span>
              <span className="wrong-col-count">{s.count}</span>
            </button>
          ))}
        </div>
      </div>

      <div className="wrong-col wrong-col-cards">
        <div className="wrong-col-title">错题（{items.length}）</div>
        <div className="wrong-col-scroll">
          {items.length === 0 && <div className="wrong-empty-small">该小节暂无错题</div>}
          {kpGroups.map((group) => (
            <div className="wrong-kp-group" key={group.id || group.name}>
              <div className="wrong-kp-group-head">
                <span className="wrong-kp-group-name"><BulbOutlined /> {group.name} · {group.count} 题</span>
                <Button
                  type="primary"
                  ghost
                  onClick={() => onEliminateKp(group)}
                >
                  <CheckCircleOutlined /> 消灭知识点
                </Button>
              </div>
              {group.items.map((item) => (
                <WrongCard key={item.questionId} item={item} onEliminate={onEliminateSingle} />
              ))}
            </div>
          ))}
        </div>
      </div>
    </div>
  );
}

/** 错误类型页签：按题型分组卡片 */
function TypeTab({ list, onEliminateSingle }) {
  const groups = useMemo(
    () => buildWrongStats(list).typeStats.map((t) => ({
      ...t,
      items: list.filter((it) => (it.questionType || '__unknown__') === t.type),
    })),
    [list],
  );
  return (
    <div className="wrong-type-groups">
      {groups.length === 0 && <div className="wrong-empty-small">暂无错题</div>}
      {groups.map((group) => (
        <div className="wrong-type-group" key={group.type}>
          <div className="wrong-type-group-head">
            <Tag color="blue" bordered={false}>{group.label}</Tag>
            <span className="wrong-type-group-count">{group.count} 题</span>
          </div>
          {group.items.map((item) => (
            <WrongCard key={item.questionId} item={item} onEliminate={onEliminateSingle} />
          ))}
        </div>
      ))}
    </div>
  );
}

export default function WrongBookPanel() {
  const [list, setList] = useState([]);
  const [loading, setLoading] = useState(false);
  const [drill, setDrill] = useState(null);

  const loadList = useCallback(() => {
    setLoading(true);
    listWrongQuestions({ current: 1, pageSize: 200 })
      .then((res) => setList(res?.data?.list || []))
      .catch(() => setList([]))
      .finally(() => setLoading(false));
  }, []);

  useEffect(() => {
    loadList();
  }, [loadList]);

  const stats = useMemo(() => buildWrongStats(list), [list]);

  const eliminateSingle = (item) => setDrill({ mode: 'single', originals: [item] });
  const eliminateKp = (group) => setDrill({ mode: 'kp', originals: group.items });

  const closeDrill = () => setDrill(null);
  const onEliminated = () => {
    setDrill(null);
    loadList();
  };

  return (
    <div className="wrong-panel">
      <div className="wrong-sub">共 {list.length} 题 · 按知识点 / 错题类型归纳，整组答对即可消灭错题</div>

      {loading && <div className="wrong-empty-small">加载中…</div>}
      {!loading && list.length === 0 && (
        <div className="wrong-empty">
          <CheckCircleOutlined className="wrong-empty-icon" />
          <div>暂无错题，继续保持！</div>
        </div>
      )}

      {!loading && list.length > 0 && (
        <>
          <WrongStats
            total={list.length}
            legend={stats.kpStats.map((it) => ({ key: it.id || it.name, name: it.name, count: it.count }))}
            bars={[
              {
                title: '按知识点划分的错题数据',
                items: stats.kpStats.map((it) => ({ key: it.id || it.name, name: it.name, count: it.count })),
              },
              {
                title: '按错题类型划分的错题数据',
                items: stats.typeStats.map((it) => ({ key: it.type, name: it.label, count: it.count })),
              },
            ]}
          />
          <Tabs
            items={[
              {
                key: 'kp',
                label: '知识点错题',
                children: (
                  <KnowledgeTab
                    list={list}
                    onEliminateSingle={eliminateSingle}
                    onEliminateKp={eliminateKp}
                  />
                ),
              },
              {
                key: 'type',
                label: '错误类型错题',
                children: <TypeTab list={list} onEliminateSingle={eliminateSingle} />,
              },
            ]}
          />
        </>
      )}

      <WrongDrillModal
        open={Boolean(drill)}
        mode={drill?.mode}
        originals={drill?.originals || []}
        onClose={closeDrill}
        onEliminated={onEliminated}
      />
    </div>
  );
}
