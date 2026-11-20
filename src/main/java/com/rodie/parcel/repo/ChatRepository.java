package com.rodie.parcel.repo;

import com.rodie.parcel.entity.Chat;
import com.rodie.parcel.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ChatRepository extends JpaRepository<Chat, Long> {
    Optional<Chat> findByChatId(String chatId);
    Optional<Chat> findByParcelParcelId(String parcelId);

    @Query("SELECT c FROM Chat c WHERE c.sender = :user OR c.traveler = :user OR c.receiver = :user")
    List<Chat> findUserChats(@Param("user") User user);
}
