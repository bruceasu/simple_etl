//package me.asu.simple_etl;
//
//import org.springframework.stereotype.Component;
//
//@Component
//public class AwsSecretsManagerProvider implements SecretProvider {
//
//    private final SecretsManagerClient client =
//            SecretsManagerClient.create();
//
//    @Override
//    public DbSecret get(String name) {
//        GetSecretValueResponse r = client.getSecretValue(
//                GetSecretValueRequest.builder()
//                        .secretId(name)
//                        .build()
//        );
//
//        String json = r.secretString();
//        // { "jdbcUrl": "...", "username": "...", "password": "..." }
//
//        try {
//            ObjectMapper om = new ObjectMapper();
//            return om.readValue(json, DbSecret.class);
//        } catch (Exception e) {
//            throw new RuntimeException("Failed to parse secret: " + name, e);
//        }
//    }
//}