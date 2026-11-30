package com.orbitalchemistry.service;

import com.orbitalchemistry.dto.AdminDtos.UserRow;
import com.orbitalchemistry.exception.BadRequestException;
import com.orbitalchemistry.exception.ResourceNotFoundException;
import com.orbitalchemistry.model.User;
import com.orbitalchemistry.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class UserAdminService {

    private final UserRepository users;
    public UserAdminService(UserRepository users) { this.users = users; }

    @Transactional(readOnly = true)
    public List<UserRow> list() {
        return users.findTop200ByOrderByIdDesc().stream().map(UserAdminService::row).toList();
    }

    public UserRow setRole(Long id, String role, String actorEmail) {
        User u = editable(id, actorEmail);
        u.setRole(role);
        return row(u);
    }

    public UserRow setBlocked(Long id, boolean blocked, String actorEmail) {
        User u = editable(id, actorEmail);
        u.setBlocked(blocked);
        return row(u);
    }

    /** Admins cannot change their own account here, so nobody can lock themselves out. */
    private User editable(Long id, String actorEmail) {
        User u = users.findById(id).orElseThrow(() -> new ResourceNotFoundException("User not found"));
        if (u.getEmail().equals(actorEmail)) throw new BadRequestException("You cannot change your own account here");
        return u;
    }

    private static UserRow row(User u) {
        return new UserRow(u.getId(), u.getFullName(), u.getEmail(), u.getRole(), u.isBlocked(), u.getCreatedAt());
    }
}
