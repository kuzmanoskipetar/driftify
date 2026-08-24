ALTER TABLE user_roles
    RENAME CONSTRAINT fkh8ciramu9cc9q3qcqiv4ue8a6
        TO fk_user_roles_role;

ALTER TABLE user_roles
    RENAME CONSTRAINT fkhfh9dx7w3ubf1co1vdev94g3f
        TO fk_user_roles_user;

ALTER TABLE user_roles
    ADD CONSTRAINT uq_user_roles_user_role
        UNIQUE (user_id, role_id);

CREATE INDEX idx_user_roles_role
    ON user_roles (role_id);