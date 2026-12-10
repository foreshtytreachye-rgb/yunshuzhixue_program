package com.yunshu.zhixue.modules.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yunshu.zhixue.modules.system.entity.Permission;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface PermissionMapper extends BaseMapper<Permission> {

    /** 超管：全部叶子权限码。 */
    @Select("SELECT code FROM permission WHERE type = 2 AND delete_flag = 0 ORDER BY sort_order, id")
    List<String> selectAllLeafCodes();

    /** 指定角色的叶子权限码。 */
    @Select("""
            SELECT p.code
            FROM permission p
            JOIN role_permission rp ON rp.permission_id = p.id
            WHERE rp.role_id = #{roleId} AND p.type = 2 AND p.delete_flag = 0
            ORDER BY p.sort_order, p.id
            """)
    List<String> selectLeafCodesByRoleId(@Param("roleId") Long roleId);
}
