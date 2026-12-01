/**
 * WrongBookCharts.jsx - 错题本数据分析图表（数学 / 英语共用）
 *
 * 功能:
 *   1. 环形图展示错题分布（按知识点或单元）
 *   2. 条形统计块展示任意维度的错题数量
 *
 * 被谁引用: WrongBookPanel（数学）、EnglishWrongBookPanel（英语）
 */

import '../../styles/wrongBookCharts.css';

const DONUT_COLORS = ['#4bb7e8', '#ff9f6b', '#7ed3a4', '#b08bff', '#ffc53d', '#ff7ba9', '#6bd3d3', '#a0b4c4'];

const MAX_STAT_ITEMS = 8;

/** 条目过多时保留前 N-1 项，其余合并为「其他」，避免块内出现滚动条 */
function capItems(items) {
  if (items.length <= MAX_STAT_ITEMS) return items;
  const rest = items.slice(MAX_STAT_ITEMS - 1);
  return [
    ...items.slice(0, MAX_STAT_ITEMS - 1),
    { key: '__rest__', name: `其他 ${rest.length} 项`, count: rest.reduce((sum, it) => sum + it.count, 0) },
  ];
}

/** 环形图（内联 SVG，无第三方依赖） */
export function WrongDonut({ data, total, ariaLabel = '错题分布' }) {
  const radius = 54;
  const circumference = 2 * Math.PI * radius;
  let offset = 0;
  return (
    <svg viewBox="0 0 140 140" className="wrong-donut" role="img" aria-label={ariaLabel}>
      <circle cx="70" cy="70" r={radius} fill="none" stroke="#eef4f8" strokeWidth="18" />
      {data.map((item, i) => {
        const len = total ? (item.count / total) * circumference : 0;
        const node = (
          <circle
            key={item.key}
            cx="70"
            cy="70"
            r={radius}
            fill="none"
            stroke={DONUT_COLORS[i % DONUT_COLORS.length]}
            strokeWidth="18"
            strokeDasharray={`${len} ${circumference - len}`}
            strokeDashoffset={-offset}
            transform="rotate(-90 70 70)"
          />
        );
        offset += len;
        return node;
      })}
      <text x="70" y="68" textAnchor="middle" className="wrong-donut-total">{total}</text>
      <text x="70" y="88" textAnchor="middle" className="wrong-donut-label">道错题</text>
    </svg>
  );
}

/** 统计区条形数据块 */
export function StatBars({ title, items: rawItems, emptyText = '暂无错题' }) {
  const items = capItems(rawItems);
  const max = items.reduce((m, it) => Math.max(m, it.count), 0) || 1;
  return (
    <div className="wrong-stat-block">
      <div className="wrong-stat-block-title">{title}</div>
      {items.length === 0 && <div className="wrong-stat-empty">{emptyText}</div>}
      <div className="wrong-stat-list">
        {items.map((item) => (
          <div className="wrong-stat-row" key={item.key}>
            <span className="wrong-stat-name" title={item.name}>{item.name}</span>
            <span className="wrong-stat-bar">
              <span style={{ width: `${Math.round((item.count / max) * 100)}%` }} />
            </span>
            <span className="wrong-stat-count">{item.count}</span>
          </div>
        ))}
      </div>
    </div>
  );
}

/**
 * 顶部统计区：左侧环形图 + 图例，右侧若干条形统计块。
 *
 * @param {Object} props
 * @param {Array<{key,name,count}>} props.legend 环形图数据（null 键时自动回退）
 * @param {number} props.total 错题总数
 * @param {Array<{title:string, items:Array<{key,name,count}>}>} props.bars 条形块
 * @param {string} [props.className] 额外类名（如英语用 wrong-stats--eng 加宽名称列）
 */
export function WrongStats({ legend, total, bars, className = '' }) {
  // 超长列表合并「其他」，保证环形图弧长之和仍等于总数
  const shown = capItems(legend);
  return (
    <div className={`wrong-stats ${className}`.trim()}>
      <div className="wrong-stats-pie">
        <WrongDonut data={shown} total={total} />
        <div className="wrong-donut-legend">
          {shown.map((item, i) => (
            <div className="wrong-legend-row" key={item.key}>
              <span className="wrong-legend-dot" style={{ background: DONUT_COLORS[i % DONUT_COLORS.length] }} />
              <span className="wrong-legend-name" title={item.name}>{item.name}</span>
              <span className="wrong-legend-count">{item.count}</span>
            </div>
          ))}
        </div>
      </div>
      {bars.map((bar) => (
        <StatBars key={bar.title} title={bar.title} items={bar.items} emptyText={bar.emptyText} />
      ))}
    </div>
  );
}

export default WrongStats;
