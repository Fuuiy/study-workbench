package com.example.demo.controller;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.demo.common.BusinessException;
import com.example.demo.common.ErrorCode;
import com.example.demo.common.Result;
import com.example.demo.common.UserContext;
import com.example.demo.common.Validation;
import com.example.demo.entity.Resource;
import com.example.demo.mapper.ResourceMapper;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.net.URISyntaxException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

@RestController
@RequestMapping("/resources")
public class ResourceController {

    private final ResourceMapper resourceMapper;

    public ResourceController(ResourceMapper resourceMapper) {
        this.resourceMapper = resourceMapper;
    }

    @GetMapping
    public Result<List<Resource>> list(@RequestParam(required = false) String category) {
        if (StringUtils.hasText(category)) {
            category = Validation.requireOneOf("category", category.trim(),
                    "COURSE", "NOTE", "FILE", "BOOK", "IDEA", "MISTAKE");
        }
        return Result.ok(resourceMapper.selectList(Wrappers.lambdaQuery(Resource.class)
                .eq(Resource::getUserId, UserContext.getUserId())
                .eq(StringUtils.hasText(category), Resource::getCategory, category)
                .orderByDesc(Resource::getId)));
    }

    @PostMapping
    public Result<Resource> create(@RequestBody Resource resource) {
        normalize(resource);
        resource.setId(null);
        resource.setUserId(UserContext.getUserId());
        resource.setCreatedAt(LocalDateTime.now());
        resourceMapper.insert(resource);
        return Result.ok(resource);
    }

    @PutMapping("/{id}")
    public Result<Resource> update(@PathVariable Long id, @RequestBody Resource resource) {
        Resource existing = requireOwned(id);
        normalize(resource);
        resource.setId(id);
        resource.setUserId(existing.getUserId());
        resource.setCreatedAt(existing.getCreatedAt());
        resourceMapper.updateById(resource);
        return Result.ok(resource);
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        requireOwned(id);
        resourceMapper.deleteById(id);
        return Result.ok(null);
    }

    private Resource requireOwned(Long id) {
        Resource resource = resourceMapper.selectById(id);
        if (resource == null || !Objects.equals(resource.getUserId(), UserContext.getUserId())) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "资料不存在");
        }
        return resource;
    }

    private void normalize(Resource resource) {
        if (!StringUtils.hasText(resource.getTitle())) {
            throw new BusinessException(ErrorCode.RESOURCE_TITLE_REQUIRED, "资料标题不能为空");
        }
        resource.setTitle(resource.getTitle().trim());
        Validation.requireMaxLength("资料标题", resource.getTitle(), 128);
        resource.setCategory(Validation.requireOneOf("资料分类",
                Validation.defaultIfBlank(resource.getCategory(), "NOTE"),
                "COURSE", "NOTE", "FILE", "BOOK", "IDEA", "MISTAKE"));
        resource.setUrl(Validation.trimToNull(resource.getUrl()));
        Validation.requireMaxLength("资料链接", resource.getUrl(), 512);
        requireHttpUrl(resource.getUrl());
        resource.setNote(Validation.trimToNull(resource.getNote()));
        Validation.requireMaxLength("资料备注", resource.getNote(), 1000);
        resource.setTags(Validation.trimToNull(resource.getTags()));
        Validation.requireMaxLength("标签", resource.getTags(), 128);
    }

    /**
     * 资料链接只允许 http / https，避免 javascript:、data: 等协议被前端渲染成可执行内容。
     */
    private void requireHttpUrl(String url) {
        if (url == null) {
            return;
        }
        try {
            URI uri = new URI(url);
            String scheme = uri.getScheme();
            boolean http = scheme != null
                    && (scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"));
            if (!http || !StringUtils.hasText(uri.getHost())) {
                throw new BusinessException(ErrorCode.RESOURCE_URL_INVALID, "资料链接仅支持 http / https 网址");
            }
        } catch (URISyntaxException e) {
            throw new BusinessException(ErrorCode.RESOURCE_URL_INVALID, "资料链接仅支持 http / https 网址");
        }
    }
}
