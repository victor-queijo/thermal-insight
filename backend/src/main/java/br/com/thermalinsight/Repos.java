package br.com.thermalinsight;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface UnitRepo extends JpaRepository<UnitDc, Long> {
    Optional<UnitDc> findByCode(String code);
}

interface RoomRepo extends JpaRepository<Room, Long> {
}

interface RackRepo extends JpaRepository<Rack, Long> {
}

interface ServerRepo extends JpaRepository<ServerNode, Long> {
    List<ServerNode> findByRack(Rack rack);
}

interface ReadingRepo extends JpaRepository<Reading, Long> {
}

interface EventRepo extends JpaRepository<ThrottlingEvent, Long> {
}

interface UserRepo extends JpaRepository<AppUser, Long> {
    Optional<AppUser> findByEmail(String email);
}
