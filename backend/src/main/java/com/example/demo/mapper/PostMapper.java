package com.example.demo.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.demo.entity.Post;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface PostMapper extends BaseMapper<Post> {

    /**
     * 原子调整点赞数，避免并发下「先 count 再回写」丢失计数。
     */
    @Update("UPDATE post SET like_count = GREATEST(like_count + #{delta}, 0) WHERE id = #{postId}")
    int adjustLikeCount(@Param("postId") Long postId, @Param("delta") int delta);

    @Update("UPDATE post SET favorite_count = GREATEST(favorite_count + #{delta}, 0) WHERE id = #{postId}")
    int adjustFavoriteCount(@Param("postId") Long postId, @Param("delta") int delta);

    @Update("UPDATE post SET comment_count = GREATEST(comment_count + #{delta}, 0) WHERE id = #{postId}")
    int adjustCommentCount(@Param("postId") Long postId, @Param("delta") int delta);
}
