// 年级枚举唯一来源：一年级~九年级，顺序即展示顺序。
// 后台内容/知识点管理与订单管理、学员端均从这里取，避免各页面重复维护同一份列表。
export const GRADE_VALUES = [
  '一年级',
  '二年级',
  '三年级',
  '四年级',
  '五年级',
  '六年级',
  '七年级',
  '八年级',
  '九年级',
];

// antd Select 可直接消费 { value, label } 形式
export const GRADE_OPTIONS = GRADE_VALUES.map((grade) => ({ value: grade, label: grade }));
