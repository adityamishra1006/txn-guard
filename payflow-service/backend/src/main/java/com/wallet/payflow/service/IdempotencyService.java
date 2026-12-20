package com.wallet.payflow.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wallet.payflow.entity.IdempotencyKey;
import com.wallet.payflow.exception.DuplicateIdempotencyKeyException;
import com.wallet.payflow.repository.IdempotencyKeyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import javax.swing.text.html.Option;
import java.lang.runtime.ObjectMethods;
import java.security.MessageDigest;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class IdempotencyService {
    private final IdempotencyKeyRepository idempotencyKeyRepository;
    private final ObjectMapper objectMapper;

    public <T> Optional<T> checkExisting(String key, Object requestPayload, Class<T> responseType){

        // Step 1: Search the database using the idempotency key
        Optional<IdempotencyKey> existing = idempotencyKeyRepository.findById(key);

        // Step 2: Ensure no previous request exists.
        if(existing.isEmpty()){
            return Optional.empty();
        }

        //Continue processing normally

        // Step 3: Generate a SHA-256 hash of the current request.
        String incommingHash = hash(requestPayload);

        // Step 4: Retrieve the stored database record.
        IdempotencyKey stored = existing.get();

        // Step 5: Compare current request hash with stored request hash
        // Imagine there is a request with amount 100 and later the request with same key comes with amount 1000. Here the key is same but the amount is different. which should not be allowed.
        if(!incommingHash.equals(stored.getRequestHash())){
            throw new DuplicateIdempotencyKeyException(key);
        }

        //Step 6: Convert stored JSON back to Java object. Ensures no duplocate transaction is created
        try{
            T cachedResponse = objectMapper.readValue(stored.getResponseSnapshop(), responseType);
            return Optional.of(cachedResponse);
        }catch (Exception e){
            throw new RuntimeException("Failed to deserialize cached idempotent response", e);
        }
    }

    // Called after transaction becomes successful.
    public void save(String key, Object requestPayload, Object response){
        try{
            //Create object
            IdempotencyKey record = new IdempotencyKey();
            //Fill values and save key
            record.setKey(key);
            //Save request hash
            record.setRequestHash(hash(requestPayload));
            //Convert response to JSON
            record.setResponseSnapshop(objectMapper.writeValueAsString(response));
            //Store everything to database
            idempotencyKeyRepository.save(record);
        }catch (Exception e){
            throw new RuntimeException("Failed to save idempotent response", e);
        }
    }

    // It is like creating a unique fingerprint of the request
    private String hash(Object payload){
        try{
            String json = objectMapper.writeValueAsString(payload);
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(json.getBytes());
            StringBuilder sb = new StringBuilder();
            for(byte b : bytes){
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        }catch (Exception e){
            throw new RuntimeException("Failed to hash request payload", e);
        }
    }
}
