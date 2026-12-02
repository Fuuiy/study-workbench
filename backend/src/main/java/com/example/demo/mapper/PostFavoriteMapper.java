package com.example.demo.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.demo.entity.PostFavorite;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;

@Mapper
public interface PostFavoriteMapper extends BaseMapper<PostFavorite> {

    /**
     * 幂等插入：并发下同一 (post_id,user_id) 已存在时忽略，返回 0。
     * 用 INSERT IGNORE 避免并发插入同一唯一键触发死锁 / 重复键异常。
     */
    @Insert("INSERT IGNORE INTO post_favorite (post_id, user_id, created_at) "
            + "VALUES (#{postId}, #{userId}, #{createdAt})")
    int insertIgnore(@Param("postId") Long postId, @Param("userId") Long userId,
                     @Param("createdAt") LocalDateTime createdAt);
}
