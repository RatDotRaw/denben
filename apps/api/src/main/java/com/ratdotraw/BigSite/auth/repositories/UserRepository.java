package com.ratdotraw.BigSite.auth.repositories;

import com.ratdotraw.BigSite.auth.entity.User;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public class UserRepository extends CrudRepository<User, Long> {

    @Query("")
    User findById(@Param("id") Long id);
}
