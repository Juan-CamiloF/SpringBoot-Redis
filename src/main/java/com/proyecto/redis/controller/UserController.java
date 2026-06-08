package com.proyecto.redis.controller;

import com.proyecto.redis.models.UserDTO;
import com.proyecto.redis.services.UserRedisService;
import lombok.AllArgsConstructor;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/users")
@AllArgsConstructor
public class UserController {

    //@Qualifier("dto")
    @Qualifier("entity")
    private final UserRedisService userRedisService;

    @PostMapping
    public ResponseEntity<UserDTO> saveUser(@RequestBody UserDTO userDTO) {
        UserDTO user = userRedisService.save(userDTO);
        return new ResponseEntity<>(user,HttpStatus.OK);
    }

    @GetMapping("/{id}")
    public ResponseEntity<Optional<UserDTO>> getUser(@PathVariable String id) {
        Optional<UserDTO> userDTO = userRedisService.findById(id);
        return new ResponseEntity<>(userDTO, HttpStatus.OK);
    }

    @GetMapping
    public ResponseEntity<List<UserDTO>> getUsers(){
        return new ResponseEntity<>(userRedisService.findAll(), HttpStatus.OK);
    }

    @GetMapping("/ttl/{id}")
    public ResponseEntity<Duration> getTtl(@PathVariable String id) {
        Duration duration = userRedisService.getTtl(id);
        return new ResponseEntity<>(duration, HttpStatus.OK);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteUser(@PathVariable String id) {
        userRedisService.delete(id);
        return new ResponseEntity<>(HttpStatus.OK);
    }

    @PutMapping("/{id}")
    public ResponseEntity<Void> renewTtl(@PathVariable String id) {
        userRedisService.renewTtl(id);
        return new ResponseEntity<>(HttpStatus.OK);
    }

}
