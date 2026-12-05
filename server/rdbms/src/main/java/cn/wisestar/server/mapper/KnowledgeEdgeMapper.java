package cn.wisestar.server.mapper;

import cn.wisestar.server.domain.model.KnowledgeEdge;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * KnowledgeEdge Mapper（MyBatis-Plus 基础 CRUD + 逻辑删除行的查询/恢复）。
 *
 * <p>边表有 {@code (from_id, to_id, relation)} 唯一索引，逻辑删除的行仍占位；
 * 重复保存同一关系时必须命中旧行并恢复（{@link #revive}），否则插入会撞唯一键。</p>
 *
 * @author wisestar
 * @date 2026/11/30
 */
public interface KnowledgeEdgeMapper extends BaseMapper<KnowledgeEdge> {

	/**
	 * 查询同一三元组的关系（包含已逻辑删除的行）。
	 */
	@Select("SELECT * FROM t_knowledge_edge WHERE from_id = #{fromId} AND to_id = #{toId} "
			+ "AND relation = #{relation} LIMIT 1")
	KnowledgeEdge selectAny(@Param("fromId") String fromId, @Param("toId") String toId,
			@Param("relation") String relation);

	/**
	 * 恢复/更新关系边（显式把 is_deleted 置 0，绕过逻辑删除过滤）。
	 */
	@Update("UPDATE t_knowledge_edge SET strength = #{edge.strength}, note = #{edge.note}, is_deleted = 0, "
			+ "update_at = CURRENT_TIMESTAMP WHERE id = #{edge.id}")
	int revive(@Param("edge") KnowledgeEdge edge);

}
