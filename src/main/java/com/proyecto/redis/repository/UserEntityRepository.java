package com.proyecto.redis.repository;

import com.proyecto.redis.models.UserEntity;
import org.springframework.data.repository.CrudRepository;

public interface UserEntityRepository extends CrudRepository<UserEntity, String> {

}
