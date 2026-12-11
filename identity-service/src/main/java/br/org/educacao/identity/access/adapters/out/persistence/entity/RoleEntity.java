package br.org.educacao.identity.access.adapters.out.persistence.entity;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "role")
public class RoleEntity {

    @Id
    private UUID id;

    @Column(nullable = false, unique = true, length = 64)
    private String code;

    @Column(nullable = false, length = 256)
    private String description;

    @Column(nullable = false)
    private int rank;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "role_permission", joinColumns = @JoinColumn(name = "role_id"))
    @Column(name = "permission_code", length = 128)
    private Set<String> permissions = new HashSet<>();

    protected RoleEntity() {
    }

    public RoleEntity(UUID id, String code, String description, int rank, Set<String> permissions) {
        this.id = id;
        this.code = code;
        this.description = description;
        this.rank = rank;
        this.permissions = new HashSet<>(permissions);
    }

    public UUID getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public String getDescription() {
        return description;
    }

    public int getRank() {
        return rank;
    }

    public Set<String> getPermissions() {
        return Set.copyOf(permissions);
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public void setRank(int rank) {
        this.rank = rank;
    }

    public void setPermissions(Set<String> permissions) {
        this.permissions = new HashSet<>(permissions);
    }
}
