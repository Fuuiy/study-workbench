package com.example.demo.service;

import com.example.demo.dto.PageResult;
import com.example.demo.dto.PostDto;
import com.example.demo.dto.PostInteractionDto;
import com.example.demo.entity.AdminAuditLog;
import com.example.demo.entity.AppUser;
import com.example.demo.entity.Plan;
import com.example.demo.entity.Post;
import com.example.demo.entity.PostComment;
import com.example.demo.entity.PostFavorite;
import com.example.demo.entity.PostImage;
import com.example.demo.mapper.AdminAuditLogMapper;
import com.example.demo.mapper.AppUserMapper;
import com.example.demo.mapper.PlanMapper;
import com.example.demo.mapper.PostCommentMapper;
import com.example.demo.mapper.PostFavoriteMapper;
import com.example.demo.mapper.PostImageMapper;
import com.example.demo.mapper.PostLikeMapper;
import com.example.demo.mapper.PostMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PostServiceTest {

    @Mock
    private PostMapper postMapper;
    @Mock
    private PostImageMapper imageMapper;
    @Mock
    private PostLikeMapper likeMapper;
    @Mock
    private PostFavoriteMapper favoriteMapper;
    @Mock
    private PostCommentMapper commentMapper;
    @Mock
    private AppUserMapper userMapper;
    @Mock
    private PlanMapper planMapper;
    @Mock
    private PostImageStorage imageStorage;
    @Mock
    private AdminAuditLogMapper auditLogMapper;

    private PostService postService;

    @BeforeEach
    void setUp() {
        postService = new PostService(postMapper, imageMapper, likeMapper, favoriteMapper,
                commentMapper, userMapper, planMapper, imageStorage, auditLogMapper);
    }

    @Test
    @DisplayName("发帖：文字 + 多图 + 关联计划与学习状态")
    void createPostWithImagesAndPlan() {
        when(userMapper.selectById(1L)).thenReturn(user(1L, false));
        when(planMapper.selectById(10L)).thenReturn(plan(10L, 1L, "TypeScript 类型体操"));
        when(imageStorage.save(any())).thenReturn(
                new PostImageStorage.StoredImage("a.png", "image/png", 12),
                new PostImageStorage.StoredImage("b.webp", "image/webp", 16));
        when(postMapper.insert(any(Post.class))).thenAnswer(invocation -> {
            Post post = invocation.getArgument(0);
            post.setId(100L);
            return 1;
        });

        PostDto post = postService.create(1L, "今天把泛型条件类型练完了", 10L, "ONGOING", List.of(
                file("a.png", "image/png"),
                file("b.webp", "image/webp")));

        assertThat(post.id()).isEqualTo(100L);
        assertThat(post.content()).isEqualTo("今天把泛型条件类型练完了");
        assertThat(post.planTitle()).isEqualTo("TypeScript 类型体操");
        assertThat(post.studyStatus()).isEqualTo("ONGOING");
        assertThat(post.images()).hasSize(2);
        assertThat(post.images().get(0).url()).isEqualTo("/api/posts/images/a.png");
        assertThat(post.authorName()).isEqualTo("学习者1");
        assertThat(post.likeCount()).isZero();
        assertThat(post.status()).isEqualTo("ACTIVE");
    }

    @Test
    @DisplayName("停用账号不能发帖")
    void disabledUserCannotPost() {
        when(userMapper.selectById(1L)).thenReturn(user(1L, true));

        assertThatThrownBy(() -> postService.create(1L, "内容", null, null, List.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("账号已停用");
        verify(postMapper, never()).insert(any(Post.class));
    }

    @Test
    @DisplayName("关联别人的计划会被拒绝")
    void cannotAttachOthersPlan() {
        when(userMapper.selectById(1L)).thenReturn(user(1L, false));
        when(planMapper.selectById(10L)).thenReturn(plan(10L, 2L, "别人的计划"));

        assertThatThrownBy(() -> postService.create(1L, "内容", 10L, "ONGOING", List.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("关联的计划不存在");
    }

    @Test
    @DisplayName("点赞切换并原子累加计数")
    void toggleLike() {
        Post post = post(5L, 2L);
        when(userMapper.selectById(1L)).thenReturn(user(1L, false));
        when(postMapper.selectById(5L)).thenReturn(post);
        when(likeMapper.selectOne(any())).thenReturn(null);
        when(likeMapper.insertIgnore(eq(5L), eq(1L), any(LocalDateTime.class))).thenReturn(1);
        when(likeMapper.selectCount(any())).thenReturn(1L);
        when(postMapper.adjustLikeCount(5L, 1)).thenAnswer(invocation -> {
            post.setLikeCount(post.getLikeCount() + 1);
            return 1;
        });

        PostInteractionDto result = postService.toggleLike(1L, 5L);

        assertThat(result.liked()).isTrue();
        assertThat(result.likeCount()).isEqualTo(1);
        verify(likeMapper).insertIgnore(eq(5L), eq(1L), any(LocalDateTime.class));
        verify(postMapper).adjustLikeCount(5L, 1);
    }

    @Test
    @DisplayName("并发点赞命中唯一键时按已点赞处理，不返回 500")
    void toggleLikeDuplicateIsIdempotent() {
        Post post = post(5L, 2L);
        post.setLikeCount(1);
        when(userMapper.selectById(1L)).thenReturn(user(1L, false));
        when(postMapper.selectById(5L)).thenReturn(post);
        when(likeMapper.selectOne(any())).thenReturn(null);
        when(likeMapper.insertIgnore(eq(5L), eq(1L), any(LocalDateTime.class))).thenReturn(0);
        when(likeMapper.selectCount(any())).thenReturn(1L);

        PostInteractionDto result = postService.toggleLike(1L, 5L);

        assertThat(result.liked()).isTrue();
        assertThat(result.likeCount()).isEqualTo(1);
        verify(postMapper, never()).adjustLikeCount(5L, 1);
    }

    @Test
    @DisplayName("并发收藏命中唯一键时按已收藏处理，不返回 500")
    void toggleFavoriteDuplicateIsIdempotent() {
        Post post = post(5L, 2L);
        post.setFavoriteCount(1);
        when(userMapper.selectById(1L)).thenReturn(user(1L, false));
        when(postMapper.selectById(5L)).thenReturn(post);
        when(favoriteMapper.selectOne(any())).thenReturn(null);
        when(favoriteMapper.insertIgnore(eq(5L), eq(1L), any(LocalDateTime.class))).thenReturn(0);
        when(favoriteMapper.selectCount(any())).thenReturn(1L);

        PostInteractionDto result = postService.toggleFavorite(1L, 5L);

        assertThat(result.favorited()).isTrue();
        assertThat(result.favoriteCount()).isEqualTo(1);
        verify(postMapper, never()).adjustFavoriteCount(5L, 1);
    }

    @Test
    @DisplayName("取消收藏后计数归零")
    void toggleFavoriteRemovesExisting() {
        PostFavorite favorite = new PostFavorite();
        favorite.setId(8L);
        favorite.setPostId(5L);
        favorite.setUserId(1L);
        when(userMapper.selectById(1L)).thenReturn(user(1L, false));
        when(postMapper.selectById(5L)).thenReturn(post(5L, 2L));
        when(favoriteMapper.selectOne(any())).thenReturn(favorite);
        when(favoriteMapper.selectCount(any())).thenReturn(0L);
        when(favoriteMapper.deleteById(8L)).thenReturn(1);

        PostInteractionDto result = postService.toggleFavorite(1L, 5L);

        assertThat(result.favorited()).isFalse();
        assertThat(result.favoriteCount()).isZero();
        verify(favoriteMapper).deleteById(8L);
        verify(postMapper).adjustFavoriteCount(5L, -1);
    }

    @Test
    @DisplayName("评论作者可删除自己的评论，非作者不可删除")
    void deleteCommentPermissions() {
        Post post = post(5L, 1L);
        PostComment other = comment(9L, 5L, 2L);
        when(postMapper.selectById(5L)).thenReturn(post);
        when(commentMapper.selectById(9L)).thenReturn(other);
        when(commentMapper.deleteById(9L)).thenReturn(1);

        assertThatThrownBy(() -> postService.deleteComment(3L, 5L, 9L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("只能删除自己的评论");
        // 帖子作者可以删除自己帖子下的他人评论
        postService.deleteComment(1L, 5L, 9L);
        verify(commentMapper).deleteById(9L);
        verify(postMapper).adjustCommentCount(5L, -1);
    }

    @Test
    @DisplayName("只能删除自己的帖子")
    void onlyOwnerCanDeletePost() {
        when(postMapper.selectById(5L)).thenReturn(post(5L, 2L));

        assertThatThrownBy(() -> postService.deletePost(1L, 5L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("只能删除自己的帖子");
    }

    @Test
    @DisplayName("删除帖子时同时清理图片文件")
    void deletePostCleansImages() {
        when(postMapper.selectById(5L)).thenReturn(post(5L, 1L));
        PostImage image = new PostImage();
        image.setPostId(5L);
        image.setFileName("a.png");
        when(imageMapper.selectList(any())).thenReturn(List.of(image));

        postService.deletePost(1L, 5L);

        verify(postMapper).deleteById(5L);
        verify(imageStorage).deleteQuietly("a.png");
    }

    @Test
    @DisplayName("Feed 分页：返回总数、当前页数据与是否还有更多")
    void feedPaginates() {
        Post newest = post(2L, 2L);
        Post older = post(1L, 2L);
        when(postMapper.selectCount(any())).thenReturn(25L);
        when(postMapper.selectList(any())).thenReturn(List.of(newest, older));
        when(userMapper.selectBatchIds(any())).thenReturn(List.of(user(2L, false)));
        when(imageMapper.selectList(any())).thenReturn(List.of());
        when(likeMapper.selectList(any())).thenReturn(List.of());
        when(favoriteMapper.selectList(any())).thenReturn(List.of());

        PageResult<PostDto> feed = postService.feed(1L, "hot", 1, 10);

        assertThat(feed.items()).extracting(PostDto::id).containsExactly(2L, 1L);
        assertThat(feed.page()).isEqualTo(1);
        assertThat(feed.size()).isEqualTo(10);
        assertThat(feed.total()).isEqualTo(25);
        assertThat(feed.hasMore()).isTrue();
    }

    @Test
    @DisplayName("写库失败时清理已落盘的图片，避免孤儿文件")
    void createCleansImagesWhenDbFails() {
        when(userMapper.selectById(1L)).thenReturn(user(1L, false));
        when(imageStorage.save(any())).thenReturn(
                new PostImageStorage.StoredImage("a.png", "image/png", 12));
        when(postMapper.insert(any(Post.class))).thenThrow(new RuntimeException("db down"));

        assertThatThrownBy(() -> postService.create(1L, "内容", null, null,
                List.of(file("a.png", "image/png"))))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("db down");
        verify(imageStorage).deleteQuietly("a.png");
    }

    @Test
    @DisplayName("管理员下架帖子写入 TAKE_DOWN_POST 审计日志")
    void adminTakeDownWritesAuditLog() {
        when(userMapper.selectById(1L)).thenReturn(user(1L, false));
        when(userMapper.selectById(9L)).thenReturn(admin(9L));
        when(userMapper.selectById(2L)).thenReturn(user(2L, false));
        Post post = post(5L, 2L);
        when(postMapper.selectById(5L)).thenReturn(post);

        assertThatThrownBy(() -> postService.takeDown(1L, 5L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("需要管理员权限");

        postService.takeDown(9L, 5L);
        assertThat(post.getStatus()).isEqualTo("REMOVED");
        verify(postMapper).updateById(post);

        ArgumentCaptor<AdminAuditLog> captor = ArgumentCaptor.forClass(AdminAuditLog.class);
        verify(auditLogMapper).insert(captor.capture());
        AdminAuditLog log = captor.getValue();
        assertThat(log.getAction()).isEqualTo("TAKE_DOWN_POST");
        assertThat(log.getOperatorId()).isEqualTo(9L);
        assertThat(log.getOperatorUsername()).isEqualTo("user9");
        assertThat(log.getTargetId()).isEqualTo(5L);
        assertThat(log.getTargetUsername()).isEqualTo("user2");
    }

    private MockMultipartFile file(String name, String contentType) {
        return new MockMultipartFile("images", name, contentType, new byte[]{1, 2, 3});
    }

    private AppUser user(long id, boolean disabled) {
        AppUser user = new AppUser();
        user.setId(id);
        user.setUsername("user" + id);
        user.setDisplayName("学习者" + id);
        user.setDisabled(disabled);
        return user;
    }

    private AppUser admin(long id) {
        AppUser user = user(id, false);
        user.setIsAdmin(true);
        return user;
    }

    private Plan plan(long id, long userId, String title) {
        Plan plan = new Plan();
        plan.setId(id);
        plan.setUserId(userId);
        plan.setTitle(title);
        return plan;
    }

    private Post post(long id, long userId) {
        Post post = new Post();
        post.setId(id);
        post.setUserId(userId);
        post.setContent("内容");
        post.setStatus("ACTIVE");
        post.setLikeCount(0);
        post.setFavoriteCount(0);
        post.setCommentCount(0);
        post.setCreatedAt(LocalDateTime.now());
        return post;
    }

    private PostComment comment(long id, long postId, long userId) {
        PostComment comment = new PostComment();
        comment.setId(id);
        comment.setPostId(postId);
        comment.setUserId(userId);
        comment.setContent("评论");
        comment.setCreatedAt(LocalDateTime.now());
        return comment;
    }
}
