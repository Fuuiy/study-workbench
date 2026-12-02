package com.example.demo.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.demo.dto.PageResult;
import com.example.demo.dto.PostCommentDto;
import com.example.demo.dto.PostDetailDto;
import com.example.demo.dto.PostDto;
import com.example.demo.dto.PostInteractionDto;
import com.example.demo.entity.AdminAuditLog;
import com.example.demo.entity.AppUser;
import com.example.demo.entity.Plan;
import com.example.demo.common.BusinessException;
import com.example.demo.common.ErrorCode;
import com.example.demo.entity.Post;
import com.example.demo.entity.PostComment;
import com.example.demo.entity.PostFavorite;
import com.example.demo.entity.PostImage;
import com.example.demo.entity.PostLike;
import com.example.demo.mapper.AdminAuditLogMapper;
import com.example.demo.mapper.AppUserMapper;
import com.example.demo.mapper.PlanMapper;
import com.example.demo.mapper.PostCommentMapper;
import com.example.demo.mapper.PostFavoriteMapper;
import com.example.demo.mapper.PostImageMapper;
import com.example.demo.mapper.PostLikeMapper;
import com.example.demo.mapper.PostMapper;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 学习广场：发帖、Feed 排序、点赞 / 收藏 / 评论、删除权限与管理员下架。
 * 所有内容只对登录用户开放；图片保存在本地磁盘，经鉴权接口读取。
 */
@Service
public class PostService {

    private static final int MAX_IMAGES = 9;
    private static final int MAX_CONTENT = 2000;
    private static final int MAX_COMMENT = 500;
    private static final int MAX_PAGE_SIZE = 50;
    private static final int MAX_PAGE = 10000;
    private static final String ACTIVE = "ACTIVE";
    private static final String REMOVED = "REMOVED";

    private final PostMapper postMapper;
    private final PostImageMapper imageMapper;
    private final PostLikeMapper likeMapper;
    private final PostFavoriteMapper favoriteMapper;
    private final PostCommentMapper commentMapper;
    private final AppUserMapper userMapper;
    private final PlanMapper planMapper;
    private final PostImageStorage imageStorage;
    private final AdminAuditLogMapper auditLogMapper;

    public PostService(PostMapper postMapper, PostImageMapper imageMapper, PostLikeMapper likeMapper,
                       PostFavoriteMapper favoriteMapper, PostCommentMapper commentMapper,
                       AppUserMapper userMapper, PlanMapper planMapper, PostImageStorage imageStorage,
                       AdminAuditLogMapper auditLogMapper) {
        this.postMapper = postMapper;
        this.imageMapper = imageMapper;
        this.likeMapper = likeMapper;
        this.favoriteMapper = favoriteMapper;
        this.commentMapper = commentMapper;
        this.userMapper = userMapper;
        this.planMapper = planMapper;
        this.imageStorage = imageStorage;
        this.auditLogMapper = auditLogMapper;
    }

    public PageResult<PostDto> feed(Long userId, String sort, int page, int size) {
        int pageNo = normalizePage(page);
        int pageSize = normalizeSize(size);
        Long count = postMapper.selectCount(Wrappers.lambdaQuery(Post.class)
                .eq(Post::getStatus, ACTIVE));
        long total = count == null ? 0 : count;
        if (total == 0) {
            return PageResult.of(List.of(), pageNo, pageSize, 0);
        }
        int offset = (pageNo - 1) * pageSize;
        List<Post> posts;
        if ("hot".equalsIgnoreCase(sort)) {
            // 热度用现有计数列直接排序，避免把所有帖子加载到内存再排序
            posts = postMapper.selectList(Wrappers.<Post>query()
                    .eq("status", ACTIVE)
                    .last("ORDER BY (like_count * 3 + favorite_count * 2 + comment_count * 4) DESC, "
                            + "created_at DESC, id DESC LIMIT " + pageSize + " OFFSET " + offset));
        } else {
            posts = postMapper.selectList(Wrappers.lambdaQuery(Post.class)
                    .eq(Post::getStatus, ACTIVE)
                    .orderByDesc(Post::getCreatedAt)
                    .orderByDesc(Post::getId)
                    .last("LIMIT " + pageSize + " OFFSET " + offset));
        }
        return PageResult.of(mapPosts(userId, posts), pageNo, pageSize, total);
    }

    public PostDetailDto detail(Long userId, Long postId, int commentPage, int commentSize) {
        Post post = requireActivePost(postId);
        PostDto postDto = mapPosts(userId, List.of(post)).get(0);
        return new PostDetailDto(postDto, commentsPage(postId, commentPage, commentSize));
    }

    public PageResult<PostCommentDto> commentsPage(Long postId, int page, int size) {
        requireActivePost(postId);
        int pageNo = normalizePage(page);
        int pageSize = normalizeSize(size);
        Long count = commentMapper.selectCount(Wrappers.lambdaQuery(PostComment.class)
                .eq(PostComment::getPostId, postId));
        long total = count == null ? 0 : count;
        int offset = (pageNo - 1) * pageSize;
        List<PostComment> comments = commentMapper.selectList(Wrappers.lambdaQuery(PostComment.class)
                .eq(PostComment::getPostId, postId)
                .orderByAsc(PostComment::getCreatedAt)
                .orderByAsc(PostComment::getId)
                .last("LIMIT " + pageSize + " OFFSET " + offset));
        Map<Long, AppUser> users = usersOf(comments.stream().map(PostComment::getUserId).toList());
        List<PostCommentDto> dtos = comments.stream()
                .map(comment -> toCommentDto(comment, users))
                .toList();
        return PageResult.of(dtos, pageNo, pageSize, total);
    }

    @Transactional
    public PostDto create(Long userId, String content, Long planId, String studyStatus,
                          List<MultipartFile> images) {
        AppUser author = requireActiveUser(userId);
        String text = content == null ? "" : content.trim();
        if (text.isEmpty()) {
            throw new BusinessException(ErrorCode.POST_CONTENT_REQUIRED, "帖子文字不能为空");
        }
        if (text.length() > MAX_CONTENT) {
            throw new BusinessException(ErrorCode.POST_CONTENT_TOO_LONG, "帖子文字不能超过 2000 个字符");
        }

        String planTitle = null;
        String normalizedStatus = null;
        if (planId != null) {
            Plan plan = planMapper.selectById(planId);
            if (plan == null || !Objects.equals(plan.getUserId(), userId)) {
                throw new BusinessException(ErrorCode.PLAN_REFERENCE_NOT_FOUND, "关联的计划不存在");
            }
            planTitle = plan.getTitle();
            normalizedStatus = normalizeStudyStatus(studyStatus);
        }

        List<MultipartFile> uploads = images == null ? List.of()
                : images.stream().filter(file -> file != null && !file.isEmpty()).toList();
        if (uploads.size() > MAX_IMAGES) {
            throw new BusinessException(ErrorCode.POST_IMAGE_LIMIT, "最多只能上传 9 张图片");
        }
        List<PostImageStorage.StoredImage> stored = new ArrayList<>();
        try {
            for (MultipartFile upload : uploads) {
                stored.add(imageStorage.save(upload));
            }
        } catch (RuntimeException e) {
            stored.forEach(image -> imageStorage.deleteQuietly(image.fileName()));
            throw e;
        }

        Post post = new Post();
        post.setUserId(userId);
        post.setContent(text);
        post.setPlanId(planId);
        post.setPlanTitle(planTitle);
        post.setStudyStatus(normalizedStatus);
        post.setLikeCount(0);
        post.setFavoriteCount(0);
        post.setCommentCount(0);
        post.setStatus(ACTIVE);
        post.setCreatedAt(LocalDateTime.now());
        List<PostImage> imageEntities = new ArrayList<>();
        try {
            postMapper.insert(post);
            for (int index = 0; index < stored.size(); index++) {
                PostImageStorage.StoredImage image = stored.get(index);
                PostImage entity = new PostImage();
                entity.setPostId(post.getId());
                entity.setFileName(image.fileName());
                entity.setContentType(image.contentType());
                entity.setSizeBytes(image.sizeBytes());
                entity.setSortOrder(index);
                entity.setCreatedAt(LocalDateTime.now());
                imageMapper.insert(entity);
                imageEntities.add(entity);
            }
        } catch (RuntimeException e) {
            // 落库失败时立即清理已写盘的图片，避免留下孤儿文件
            stored.forEach(image -> imageStorage.deleteQuietly(image.fileName()));
            throw e;
        }
        // 事务最终回滚时（外层调用方回滚等）再兜底清理一次，已提交/已清理都安全幂等
        registerRollbackCleanup(stored);

        return toDto(post, imageEntities, author, false, false);
    }

    @Transactional
    public void deletePost(Long userId, Long postId) {
        Post post = requirePost(postId);
        if (!Objects.equals(post.getUserId(), userId)) {
            throw new BusinessException(ErrorCode.POST_DELETE_FORBIDDEN, "只能删除自己的帖子");
        }
        List<PostImage> images = imagesOf(List.of(postId));
        likeMapper.delete(Wrappers.lambdaQuery(PostLike.class).eq(PostLike::getPostId, postId));
        favoriteMapper.delete(Wrappers.lambdaQuery(PostFavorite.class).eq(PostFavorite::getPostId, postId));
        commentMapper.delete(Wrappers.lambdaQuery(PostComment.class).eq(PostComment::getPostId, postId));
        imageMapper.delete(Wrappers.lambdaQuery(PostImage.class).eq(PostImage::getPostId, postId));
        postMapper.deleteById(postId);
        images.forEach(image -> imageStorage.deleteQuietly(image.getFileName()));
    }

    @Transactional
    public PostInteractionDto toggleLike(Long userId, Long postId) {
        requireActiveUser(userId);
        requireActivePost(postId);
        PostLike existing = likeMapper.selectOne(Wrappers.lambdaQuery(PostLike.class)
                .eq(PostLike::getPostId, postId)
                .eq(PostLike::getUserId, userId)
                .last("LIMIT 1"));
        if (existing == null) {
            // 并发下同一条点赞只累加一次：插入成功（1）才 +1，重复插入被忽略
            if (likeMapper.insertIgnore(postId, userId, LocalDateTime.now()) > 0) {
                postMapper.adjustLikeCount(postId, 1);
            }
        } else if (likeMapper.deleteById(existing.getId()) > 0) {
            postMapper.adjustLikeCount(postId, -1);
        }
        return interactionState(postId, userId);
    }

    @Transactional
    public PostInteractionDto toggleFavorite(Long userId, Long postId) {
        requireActiveUser(userId);
        requireActivePost(postId);
        PostFavorite existing = favoriteMapper.selectOne(Wrappers.lambdaQuery(PostFavorite.class)
                .eq(PostFavorite::getPostId, postId)
                .eq(PostFavorite::getUserId, userId)
                .last("LIMIT 1"));
        if (existing == null) {
            // 并发下同一条收藏只累加一次：插入成功（1）才 +1，重复插入被忽略
            if (favoriteMapper.insertIgnore(postId, userId, LocalDateTime.now()) > 0) {
                postMapper.adjustFavoriteCount(postId, 1);
            }
        } else if (favoriteMapper.deleteById(existing.getId()) > 0) {
            postMapper.adjustFavoriteCount(postId, -1);
        }
        return interactionState(postId, userId);
    }

    @Transactional
    public PostCommentDto comment(Long userId, Long postId, String content) {
        AppUser author = requireActiveUser(userId);
        requireActivePost(postId);
        String text = content == null ? "" : content.trim();
        if (text.isEmpty()) {
            throw new BusinessException(ErrorCode.COMMENT_CONTENT_REQUIRED, "评论内容不能为空");
        }
        if (text.length() > MAX_COMMENT) {
            throw new BusinessException(ErrorCode.COMMENT_CONTENT_TOO_LONG, "评论不能超过 500 个字符");
        }
        PostComment comment = new PostComment();
        comment.setPostId(postId);
        comment.setUserId(userId);
        comment.setContent(text);
        comment.setCreatedAt(LocalDateTime.now());
        commentMapper.insert(comment);
        postMapper.adjustCommentCount(postId, 1);
        return toCommentDto(comment, Map.of(userId, author));
    }

    @Transactional
    public void deleteComment(Long userId, Long postId, Long commentId) {
        Post post = requirePost(postId);
        PostComment comment = commentMapper.selectById(commentId);
        if (comment == null || !Objects.equals(comment.getPostId(), postId)) {
            throw new BusinessException(ErrorCode.COMMENT_NOT_FOUND, "评论不存在");
        }
        boolean commentAuthor = Objects.equals(comment.getUserId(), userId);
        boolean postAuthor = Objects.equals(post.getUserId(), userId);
        if (!commentAuthor && !postAuthor) {
            throw new BusinessException(ErrorCode.COMMENT_DELETE_FORBIDDEN, "只能删除自己的评论或自己帖子下的评论");
        }
        if (commentMapper.deleteById(commentId) > 0) {
            postMapper.adjustCommentCount(postId, -1);
        }
    }

    public List<PostDto> favorites(Long userId) {
        List<PostFavorite> favorites = favoriteMapper.selectList(Wrappers.lambdaQuery(PostFavorite.class)
                .eq(PostFavorite::getUserId, userId)
                .orderByDesc(PostFavorite::getCreatedAt)
                .orderByDesc(PostFavorite::getId));
        if (favorites.isEmpty()) {
            return List.of();
        }
        List<Long> ids = favorites.stream().map(PostFavorite::getPostId).toList();
        Map<Long, Post> posts = postMapper.selectBatchIds(ids).stream()
                .filter(post -> ACTIVE.equals(post.getStatus()))
                .collect(Collectors.toMap(Post::getId, post -> post));
        List<Post> ordered = favorites.stream()
                .map(favorite -> posts.get(favorite.getPostId()))
                .filter(Objects::nonNull)
                .toList();
        return mapPosts(userId, ordered);
    }

    /**
     * 管理员帖子列表：包含已下架帖子，按发布时间倒序分页。
     */
    public PageResult<PostDto> adminList(Long adminId, int page, int size) {
        int pageNo = normalizePage(page);
        int pageSize = normalizeSize(size);
        Long count = postMapper.selectCount(Wrappers.lambdaQuery(Post.class));
        long total = count == null ? 0 : count;
        if (total == 0) {
            return PageResult.of(List.of(), pageNo, pageSize, 0);
        }
        int offset = (pageNo - 1) * pageSize;
        List<Post> posts = postMapper.selectList(Wrappers.lambdaQuery(Post.class)
                .orderByDesc(Post::getCreatedAt)
                .orderByDesc(Post::getId)
                .last("LIMIT " + pageSize + " OFFSET " + offset));
        return PageResult.of(mapPosts(adminId, posts), pageNo, pageSize, total);
    }

    @Transactional
    public void takeDown(Long adminId, Long postId) {
        AppUser operator = requireAdmin(adminId);
        Post post = requirePost(postId);
        if (REMOVED.equals(post.getStatus())) {
            return;
        }
        post.setStatus(REMOVED);
        postMapper.updateById(post);

        AppUser author = userMapper.selectById(post.getUserId());
        AdminAuditLog log = new AdminAuditLog();
        log.setOperatorId(operator.getId());
        log.setOperatorUsername(operator.getUsername());
        log.setAction("TAKE_DOWN_POST");
        log.setTargetId(post.getId());
        log.setTargetUsername(author == null ? "unknown" : author.getUsername());
        log.setDetail("下架了帖子 #" + post.getId() + "，作者 "
                + (author == null ? "unknown" : author.getUsername()) + "：" + excerpt(post.getContent()));
        log.setCreatedAt(LocalDateTime.now());
        auditLogMapper.insert(log);
    }

    public Resource loadImage(String fileName) {
        return imageStorage.load(fileName);
    }

    public String imageContentType(String fileName) {
        return imageStorage.contentTypeOf(fileName);
    }

    private List<PostDto> mapPosts(Long currentUserId, List<Post> posts) {
        if (posts.isEmpty()) {
            return List.of();
        }
        List<Long> postIds = posts.stream().map(Post::getId).toList();
        Map<Long, AppUser> users = usersOf(posts.stream().map(Post::getUserId).toList());
        Map<Long, List<PostImage>> images = imagesOf(postIds).stream()
                .collect(Collectors.groupingBy(PostImage::getPostId));
        Set<Long> liked = postIds.isEmpty() ? Set.of() : likeMapper.selectList(Wrappers.lambdaQuery(PostLike.class)
                        .eq(PostLike::getUserId, currentUserId)
                        .in(PostLike::getPostId, postIds))
                .stream().map(PostLike::getPostId).collect(Collectors.toCollection(HashSet::new));
        Set<Long> favorited = postIds.isEmpty() ? Set.of() : favoriteMapper.selectList(Wrappers.lambdaQuery(PostFavorite.class)
                        .eq(PostFavorite::getUserId, currentUserId)
                        .in(PostFavorite::getPostId, postIds))
                .stream().map(PostFavorite::getPostId).collect(Collectors.toCollection(HashSet::new));

        List<PostDto> result = new ArrayList<>();
        for (Post post : posts) {
            AppUser author = users.get(post.getUserId());
            result.add(toDto(post, images.getOrDefault(post.getId(), List.of()), author,
                    liked.contains(post.getId()), favorited.contains(post.getId())));
        }
        return result;
    }

    private PostDto toDto(Post post, List<PostImage> images, AppUser author,
                          boolean liked, boolean favorited) {
        List<PostDto.ImageDto> imageDtos = images.stream()
                .sorted(Comparator.comparing(PostImage::getSortOrder, Comparator.nullsLast(Integer::compareTo))
                        .thenComparing(PostImage::getId, Comparator.nullsLast(Long::compareTo)))
                .map(image -> new PostDto.ImageDto(
                        image.getId(),
                        "/api/posts/images/" + image.getFileName(),
                        image.getContentType()))
                .toList();
        return new PostDto(
                post.getId(),
                post.getUserId(),
                author == null ? "未知用户" : displayName(author),
                post.getContent(),
                post.getPlanId(),
                post.getPlanTitle(),
                post.getStudyStatus(),
                imageDtos,
                value(post.getLikeCount()),
                value(post.getFavoriteCount()),
                value(post.getCommentCount()),
                liked,
                favorited,
                post.getStatus(),
                post.getCreatedAt()
        );
    }

    private PostCommentDto toCommentDto(PostComment comment, Map<Long, AppUser> users) {
        AppUser author = users.get(comment.getUserId());
        return new PostCommentDto(
                comment.getId(),
                comment.getPostId(),
                comment.getUserId(),
                author == null ? "未知用户" : displayName(author),
                comment.getContent(),
                comment.getCreatedAt()
        );
    }

    private Map<Long, AppUser> usersOf(List<Long> userIds) {
        List<Long> ids = userIds.stream().filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        return userMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(AppUser::getId, user -> user, (a, b) -> a));
    }

    private List<PostImage> imagesOf(List<Long> postIds) {
        if (postIds.isEmpty()) {
            return List.of();
        }
        return imageMapper.selectList(Wrappers.lambdaQuery(PostImage.class)
                .in(PostImage::getPostId, postIds)
                .orderByAsc(PostImage::getSortOrder)
                .orderByAsc(PostImage::getId));
    }

    private PostInteractionDto interactionState(Long postId, Long userId) {
        Post post = requirePost(postId);
        boolean liked = likeMapper.selectCount(Wrappers.lambdaQuery(PostLike.class)
                .eq(PostLike::getPostId, postId)
                .eq(PostLike::getUserId, userId)) > 0;
        boolean favorited = favoriteMapper.selectCount(Wrappers.lambdaQuery(PostFavorite.class)
                .eq(PostFavorite::getPostId, postId)
                .eq(PostFavorite::getUserId, userId)) > 0;
        return new PostInteractionDto(liked, favorited, post.getLikeCount(), post.getFavoriteCount());
    }

    private Post requireActivePost(Long postId) {
        Post post = requirePost(postId);
        if (!ACTIVE.equals(post.getStatus())) {
            throw new BusinessException(ErrorCode.POST_NOT_FOUND, "帖子不存在或已下架");
        }
        return post;
    }

    private Post requirePost(Long postId) {
        Post post = postId == null ? null : postMapper.selectById(postId);
        if (post == null) {
            throw new BusinessException(ErrorCode.POST_NOT_FOUND, "帖子不存在");
        }
        return post;
    }

    private AppUser requireActiveUser(Long userId) {
        AppUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.ACCOUNT_NOT_FOUND, "账号不存在");
        }
        if (Boolean.TRUE.equals(user.getDisabled())) {
            throw new BusinessException(ErrorCode.POST_ACCOUNT_DISABLED, "账号已停用，不能发帖或评论");
        }
        return user;
    }

    private AppUser requireAdmin(Long userId) {
        AppUser user = userMapper.selectById(userId);
        if (user == null || !Boolean.TRUE.equals(user.getIsAdmin())) {
            throw new BusinessException(ErrorCode.ADMIN_REQUIRED, "需要管理员权限");
        }
        return user;
    }

    private int normalizePage(int page) {
        if (page > MAX_PAGE) {
            throw new BusinessException(ErrorCode.PAGE_TOO_LARGE, "页码过大");
        }
        return Math.max(page, 1);
    }

    private int normalizeSize(int size) {
        return Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
    }

    private String excerpt(String content) {
        String text = content == null ? "" : content.trim();
        return text.length() <= 40 ? text : text.substring(0, 40) + "…";
    }

    private void registerRollbackCleanup(List<PostImageStorage.StoredImage> stored) {
        if (stored.isEmpty() || !TransactionSynchronizationManager.isSynchronizationActive()) {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_COMMITTED) {
                    stored.forEach(image -> imageStorage.deleteQuietly(image.fileName()));
                }
            }
        });
    }

    private String normalizeStudyStatus(String studyStatus) {
        if (!StringUtils.hasText(studyStatus)) {
            throw new BusinessException(ErrorCode.POST_STUDY_STATUS_INVALID, "关联计划时请选择进行中或已完成");
        }
        String value = studyStatus.trim().toUpperCase();
        if (!"ONGOING".equals(value) && !"COMPLETED".equals(value)) {
            throw new BusinessException(ErrorCode.POST_STUDY_STATUS_INVALID, "学习状态只能是进行中或已完成");
        }
        return value;
    }

    private int value(Integer number) {
        return number == null ? 0 : number;
    }

    private String displayName(AppUser user) {
        return StringUtils.hasText(user.getDisplayName()) ? user.getDisplayName() : user.getUsername();
    }
}
