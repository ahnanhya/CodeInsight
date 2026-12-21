package com.codelens.backend.controller;
import com.codelens.backend.service.GitActivityService;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
@RestController
@RequestMapping("/api/git-activity")
public class GitActivityController {
 private final GitActivityService service; private final com.fasterxml.jackson.databind.ObjectMapper mapper;
 public GitActivityController(GitActivityService service,com.fasterxml.jackson.databind.ObjectMapper mapper){this.service=service;this.mapper=mapper;}
 @PostMapping(value="/webhook", consumes=MediaType.APPLICATION_JSON_VALUE)
 public ResponseEntity<Void> webhook(@RequestHeader(value="X-Hub-Signature-256",required=false) String signature,@RequestHeader(value="X-GitHub-Event",required=false) String event,@RequestBody String raw) throws Exception {
  if(!service.validSignature(raw,signature)) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
  if(!"push".equals(event)) return ResponseEntity.ok().build();
  Map<String,Object> payload=mapper.readValue(raw,new com.fasterxml.jackson.core.type.TypeReference<Map<String,Object>>(){}); service.acceptPush(payload); return ResponseEntity.accepted().build();
 }
 @GetMapping public Map<String,Object> dashboard(@RequestParam(required=false) String repository){return service.dashboard(repository);}
}
