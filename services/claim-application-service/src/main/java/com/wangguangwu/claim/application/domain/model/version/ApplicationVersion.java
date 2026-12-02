package com.wangguangwu.claim.application.domain.model.version;

import com.wangguangwu.claim.application.domain.model.application.ProcessBatchNo;
import com.wangguangwu.claim.application.domain.model.application.SignNo;
import com.wangguangwu.claim.application.domain.model.material.ClaimMaterial;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * 申请版本。一轮受理对应一份快照；材料属于该轮次要保存的内容，随版本一起写入。
 * <p>
 * 材料不单独更新：重新受理会生成新版本与新一批材料，历史材料按批次保留。
 *
 * @author wangguangwu
 */
public record ApplicationVersion(SignNo signNo,
                                 ProcessBatchNo batchNo,
                                 int versionNo,
                                 ApplicationSnapshot snapshot,
                                 List<ClaimMaterial> materials,
                                 LocalDateTime createdAt) {

    public ApplicationVersion {
        Objects.requireNonNull(signNo, "signNo 不能为空");
        Objects.requireNonNull(batchNo, "batchNo 不能为空");
        Objects.requireNonNull(snapshot, "snapshot 不能为空");
        if (versionNo < 1) {
            throw new IllegalArgumentException("versionNo 必须从 1 开始");
        }
        materials = materials == null ? List.of() : List.copyOf(materials);
        createdAt = createdAt == null ? LocalDateTime.now() : createdAt;
    }

    public static ApplicationVersion snapshot(SignNo signNo,
                                              ProcessBatchNo batchNo,
                                              int versionNo,
                                              ApplicationSnapshot snapshot,
                                              List<ClaimMaterial> materials) {
        return new ApplicationVersion(signNo, batchNo, versionNo, snapshot, materials, LocalDateTime.now());
    }
}
