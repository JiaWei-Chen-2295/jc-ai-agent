package fun.javierchen.jcaiagentbackend.controller;

import fun.javierchen.jcaiagentbackend.app.AiModelAdminService;
import fun.javierchen.jcaiagentbackend.app.AiModelCatalog;
import fun.javierchen.jcaiagentbackend.app.AiModelDefinition;
import fun.javierchen.jcaiagentbackend.common.BaseResponse;
import fun.javierchen.jcaiagentbackend.common.ErrorCode;
import fun.javierchen.jcaiagentbackend.common.ResultUtils;
import fun.javierchen.jcaiagentbackend.config.ApiKeyEncryptor;
import fun.javierchen.jcaiagentbackend.controller.dto.AiModelConfigRequest;
import fun.javierchen.jcaiagentbackend.controller.dto.AiModelVO;
import fun.javierchen.jcaiagentbackend.exception.ThrowUtils;
import fun.javierchen.jcaiagentbackend.model.entity.AiModelConfig;
import fun.javierchen.jcaiagentbackend.model.entity.User;
import fun.javierchen.jcaiagentbackend.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * AI 模型管理接口
 *
 * <ul>
 *   <li>{@code GET  /ai/models}             — 公开：获取已启用的模型列表（供前端下拉框）</li>
 *   <li>{@code GET  /ai/admin/models}        — 管理员：获取全部模型（含禁用）</li>
 *   <li>{@code POST /ai/admin/models}        — 管理员：新增模型配置</li>
 *   <li>{@code PUT  /ai/admin/models/{id}}   — 管理员：更新模型配置</li>
 *   <li>{@code PATCH /ai/admin/models/{id}/toggle} — 管理员：启用/禁用模型</li>
 *   <li>{@code DELETE /ai/admin/models/{id}} — 管理员：删除模型配置</li>
 * </ul>
 */
@Slf4j
@RestController
@RequestMapping("/ai")
@RequiredArgsConstructor
@Tag(name = "AI 模型管理", description = "用户模型列表 + 管理员 CRUD")
public class AiModelController {

    private final AiModelCatalog aiModelCatalog;
    private final AiModelAdminService aiModelAdminService;
    private final ApiKeyEncryptor apiKeyEncryptor;

    @Resource
    private UserService userService;

    // -------------------------------------------------------------------------
    // 公开接口
    // -------------------------------------------------------------------------

    @GetMapping(value = "/models", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "获取可用模型列表", description = "返回所有已启用的 AI 模型，供前端下拉框展示。")
    public BaseResponse<List<AiModelVO>> listModels() {
        List<AiModelVO> vos = aiModelCatalog.listModels(false).stream()
                .map(this::toPublicVO)
                .toList();
        return ResultUtils.success(vos);
    }

    // -------------------------------------------------------------------------
    // 管理员接口
    // -------------------------------------------------------------------------

    @GetMapping(value = "/admin/models", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "【管理员】获取全部模型（含禁用）")
    public BaseResponse<List<AiModelVO>> listAllModels(jakarta.servlet.http.HttpServletRequest request) {
        requireAdmin(request);
        List<AiModelVO> vos = aiModelCatalog.listModels(true).stream()
                .map(this::toAdminVO)
                .toList();
        return ResultUtils.success(vos);
    }

    @PostMapping(value = "/admin/models", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "【管理员】新增模型配置")
    public BaseResponse<AiModelVO> createModel(
            @RequestBody AiModelConfigRequest req,
            jakarta.servlet.http.HttpServletRequest request) {
        requireAdmin(request);
        AiModelConfig saved = aiModelAdminService.create(req);
        return ResultUtils.success(toAdminVO(saved));
    }

    @PutMapping(value = "/admin/models/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "【管理员】更新模型配置")
    public BaseResponse<AiModelVO> updateModel(
            @PathVariable("id") Long id,
            @RequestBody AiModelConfigRequest req,
            jakarta.servlet.http.HttpServletRequest request) {
        requireAdmin(request);
        AiModelConfig saved = aiModelAdminService.update(id, req);
        return ResultUtils.success(toAdminVO(saved));
    }

    @PatchMapping(value = "/admin/models/{id}/toggle", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "【管理员】启用 / 禁用模型")
    public BaseResponse<Boolean> toggleModel(
            @PathVariable("id") Long id,
            jakarta.servlet.http.HttpServletRequest request) {
        requireAdmin(request);
        AiModelConfig saved = aiModelAdminService.toggle(id);
        return ResultUtils.success(Boolean.TRUE.equals(saved.getEnabled()));
    }

    @DeleteMapping(value = "/admin/models/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "【管理员】删除模型配置")
    public BaseResponse<Boolean> deleteModel(
            @PathVariable("id") Long id,
            jakarta.servlet.http.HttpServletRequest request) {
        requireAdmin(request);
        aiModelAdminService.delete(id);
        return ResultUtils.success(true);
    }

    // -------------------------------------------------------------------------
    // Private helpers
    // -------------------------------------------------------------------------

    private void requireAdmin(jakarta.servlet.http.HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        ThrowUtils.throwIf(!userService.isAdmin(loginUser), ErrorCode.NO_AUTH_ERROR, "Admin required");
    }

    /** 面向普通用户的 VO（不暴露 API Key、baseUrl、modelName） */
    private AiModelVO toPublicVO(AiModelCatalog.ModelView config) {
        AiModelVO vo = new AiModelVO();
        vo.setId(config.id());
        vo.setProvider(config.provider());
        vo.setModelId(config.modelId());
        vo.setDisplayName(config.displayName());
        vo.setDescription(config.description());
        vo.setIconUrl(config.iconUrl());
        vo.setSortOrder(config.sortOrder());
        vo.setEnabled(config.enabled());
        vo.setSource(config.source());
        return vo;
    }

    /** 面向管理员的 VO（脱敏 API Key） */
    private AiModelVO toAdminVO(AiModelCatalog.ModelView config) {
        AiModelVO vo = toPublicVO(config);
        vo.setModelName(config.modelName());
        vo.setBaseUrl(config.baseUrl());
        vo.setCompletionsPath(config.completionsPath());
        vo.setApiKeyEnv(config.apiKeyEnv());
        vo.setApiKeyMasked(maskApiKey(config.apiKeyEnv(), config.apiKeyEnc()));
        return vo;
    }

    private AiModelVO toAdminVO(AiModelConfig config) {
        AiModelVO vo = new AiModelVO();
        vo.setId(config.getId());
        vo.setSource(AiModelDefinition.SOURCE_DB);
        vo.setProvider(config.getProvider());
        vo.setModelId(config.getModelId());
        vo.setDisplayName(config.getDisplayName());
        vo.setDescription(config.getDescription());
        vo.setIconUrl(config.getIconUrl());
        vo.setSortOrder(config.getSortOrder());
        vo.setEnabled(config.getEnabled());
        vo.setModelName(config.getModelName());
        vo.setBaseUrl(config.getBaseUrl());
        vo.setCompletionsPath(config.getCompletionsPath());
        vo.setApiKeyEnv(config.getApiKeyEnv());
        vo.setApiKeyMasked(maskApiKey(config.getApiKeyEnv(), config.getApiKeyEnc()));
        return vo;
    }

    private String maskApiKey(String apiKeyEnv, String apiKeyEnc) {
        if (org.springframework.util.StringUtils.hasText(apiKeyEnv)) {
            return "${" + apiKeyEnv + "}";
        }
        if (!org.springframework.util.StringUtils.hasText(apiKeyEnc)) {
            return null;
        }
        return ApiKeyEncryptor.mask(apiKeyEncryptor.decrypt(apiKeyEnc));
    }
}
