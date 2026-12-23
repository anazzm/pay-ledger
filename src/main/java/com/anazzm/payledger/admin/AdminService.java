package com.anazzm.payledger.admin;

import com.anazzm.payledger.audit.AuditAction;
import com.anazzm.payledger.audit.AuditService;
import com.anazzm.payledger.auth.RefreshTokenService;
import com.anazzm.payledger.common.ApiException;
import com.anazzm.payledger.common.ErrorCode;
import com.anazzm.payledger.common.PageResponse;
import com.anazzm.payledger.user.Role;
import com.anazzm.payledger.user.User;
import com.anazzm.payledger.user.UserRepository;
import com.anazzm.payledger.user.UserResponse;
import com.anazzm.payledger.wallet.Wallet;
import com.anazzm.payledger.wallet.WalletRepository;
import com.anazzm.payledger.wallet.WalletStatus;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class AdminService {

    private final AdminUserRepository userSearch;
    private final UserRepository users;
    private final WalletRepository wallets;
    private final RefreshTokenService refreshTokens;
    private final AuditService audit;

    AdminService(AdminUserRepository userSearch, UserRepository users, WalletRepository wallets,
            RefreshTokenService refreshTokens, AuditService audit) {
        this.userSearch = userSearch;
        this.users = users;
        this.wallets = wallets;
        this.refreshTokens = refreshTokens;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public PageResponse<AdminUserResponse> searchUsers(String query, int page, int size) {
        return PageResponse.of(userSearch.search(query.strip(), PageRequest.of(page, size)));
    }

    @Transactional
    public void changeWalletStatus(long adminId, String walletNumber, WalletStatus status, String reason) {
        long id = wallets.findUserWalletId(walletNumber)
                .orElseThrow(() -> new ApiException(ErrorCode.WALLET_NOT_FOUND, "No wallet has this number."));
        // Taking the same lock as a transfer means no payment can be half-way through while we freeze.
        Wallet wallet = wallets.lockById(id).orElseThrow();
        wallet.changeStatus(status);
        audit.record(adminId, status == WalletStatus.FROZEN ? AuditAction.FREEZE_WALLET : AuditAction.UNFREEZE_WALLET,
                walletNumber, reason);
    }

    @Transactional
    public UserResponse changeRole(long adminId, long userId, Role role) {
        if (adminId == userId) {
            throw new ApiException(ErrorCode.CANNOT_CHANGE_OWN_ROLE, "Ask another admin to change your role.");
        }
        User user = users.findById(userId)
                .orElseThrow(() -> new ApiException(ErrorCode.USER_NOT_FOUND, "No user has this id."));
        Role previous = user.getRole();
        user.changeRole(role);
        // The old role survives only until the current access token expires.
        refreshTokens.revokeAll(userId);
        audit.record(adminId, AuditAction.CHANGE_ROLE, "user:" + userId, previous + " to " + role);
        return UserResponse.of(user);
    }
}
