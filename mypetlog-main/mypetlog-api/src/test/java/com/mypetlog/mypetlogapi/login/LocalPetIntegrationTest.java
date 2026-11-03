package com.mypetlog.mypetlogapi.login;

import tools.jackson.databind.ObjectMapper;
import com.mypetlog.entity.pet.*;
import com.mypetlog.entity.user.*;
import com.mypetlog.mypetlogapi.pet.service.PetProfileFileService;
import com.mypetlog.mypetlogapi.repository.loginRepository.*;
import com.mypetlog.mypetlogapi.repository.petRepository.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.*;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.*;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.core.io.ByteArrayResource;
import java.time.LocalDate;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@EnabledIfEnvironmentVariable(named="MYPETLOG_RUN_AUTH_TESTS",matches="true")
@org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties={"server.address=127.0.0.1","spring.jpa.hibernate.ddl-auto=validate"})
@ExtendWith(OutputCaptureExtension.class)
class LocalPetIntegrationTest {
    static {if(!"jdbc:mysql://127.0.0.1:13306/mypetlog_integration".equals(System.getenv("SPRING_DATASOURCE_URL")))throw new IllegalStateException("Pet tests require the dedicated local DB");}
    @Autowired TestRestTemplate http; @Autowired ObjectMapper json; @Autowired JdbcTemplate db;
    @Autowired UserAPIRepository users; @Autowired RoleRepository roles; @Autowired UserRoleRepository links;
    @Autowired AuthTokenAPIRepository tokens; @Autowired PasswordEncoder encoder;
    @Autowired PetAPIRepository pets; @Autowired PetTypeAPIRepository types; @Autowired PetBreedAPIRepository breeds;
    @MockitoBean PetProfileFileService files;
    private Users actor,other;private Role role;private PetType type;private PetBreed breed;private Pet ownPet,otherPet;
    private String password,access;private final List<String>sensitive=new ArrayList<>();
    @BeforeEach void fixture() throws Exception {
        String suffix=UUID.randomUUID().toString().replace("-","");password="Pet-test!"+suffix;
        role=roles.saveAndFlush(Role.builder().code("PET_IT_"+suffix).name("Synthetic pet role").build());
        actor=user("pet-"+suffix+"@example.invalid");other=user("pet-other-"+suffix+"@example.invalid");
        type=types.saveAndFlush(PetType.builder().code("PET_IT_"+suffix).name("Synthetic type").build());
        breed=breeds.saveAndFlush(PetBreed.builder().type(type).name("Synthetic breed").sizeGroup("SMALL").build());
        ownPet=pet(actor);otherPet=pet(other);
        var login=req(HttpMethod.POST,"/api/auth/login",Map.of("username",actor.getEmail(),"password",password),false);
        assertEquals(200,login.getStatusCode().value());access=json.readTree(login.getBody()).path("data").path("accessToken").asText();
        assertFalse(access.isBlank());sensitive.add(access);String cookie=login.getHeaders().getFirst(HttpHeaders.SET_COOKIE);assertNotNull(cookie);
        sensitive.add(cookie.substring("refreshToken=".length(),cookie.indexOf(';')));
    }
    private Users user(String email){var user=users.saveAndFlush(Users.builder().email(email).nickname("pet-test").passwordHash(encoder.encode(password)).enabled(true).locked(false).build());links.saveAndFlush(UserRole.builder().users(user).role(role).build());return user;}
    private Pet pet(Users owner){return pets.saveAndFlush(Pet.builder().owner(owner).breed(breed).name("Original synthetic pet").gender("MALE").birthDate(LocalDate.of(2020,1,1)).build());}
    @AfterEach void cleanup(CapturedOutput output){try{assertFalse(output.getAll().contains(password),"Password leaked");for(String value:sensitive)assertFalse(output.getAll().contains(value),"Token leaked");}
        finally{for(Users user:Arrays.asList(actor,other))if(user!=null){db.update("DELETE FROM pets WHERE owner_id=?",user.getId());tokens.deleteAll(tokens.findAllByUsers(user));links.deleteAll(links.findByUsersId(user.getId()));users.deleteById(user.getId());}
            if(breed!=null)breeds.deleteById(breed.getId());if(type!=null)types.deleteById(type.getId());if(role!=null)roles.deleteById(role.getId());}}
    private ResponseEntity<String> req(HttpMethod method,String path,Object body,boolean authenticated){var headers=new HttpHeaders();headers.setContentType(MediaType.APPLICATION_JSON);if(authenticated)headers.setBearerAuth(access);return http.exchange(path,method,new HttpEntity<>(body,headers),String.class);}
    private Map<String,Object> payload(){return new HashMap<>(Map.of("name","Updated synthetic pet","gender","FEMALE","birthDate","2021-02-03","breedId",breed.getId(),"notes","Synthetic notes","microchipNumber","synthetic-chip"));}
    private String path(long id){return "/api/user/pets/"+id;}
    private int count(){return db.queryForObject("SELECT COUNT(*) FROM pets WHERE owner_id=?",Integer.class,actor.getId());}

    @Test void createReadUpdateDeleteRoundTrip() throws Exception {
        var created=req(HttpMethod.POST,path(actor.getId()),List.of(payload()),true);assertEquals(200,created.getStatusCode().value());
        var row=json.readTree(created.getBody()).get(0);long id=row.path("id").asLong();assertTrue(id>0);assertEquals("Synthetic breed",row.path("breedName").asText());
        assertEquals(2,json.readTree(req(HttpMethod.GET,"/api/user/pets/user/"+actor.getId(),null,true).getBody()).size());
        var detail=req(HttpMethod.GET,path(id),null,true);assertEquals(200,detail.getStatusCode().value());assertTrue(json.readTree(detail.getBody()).path("success").asBoolean());
        var body=payload();body.put("name","Changed again");assertEquals(200,req(HttpMethod.PUT,path(id),body,true).getStatusCode().value());
        assertEquals("Changed again",json.readTree(req(HttpMethod.GET,path(id),null,true).getBody()).path("data").path("name").asText());
        assertEquals(200,req(HttpMethod.DELETE,path(id),null,true).getStatusCode().value());assertEquals(404,req(HttpMethod.GET,path(id),null,true).getStatusCode().value());assertEquals(1,count());
    }
    @Test void anonymousReadsAndWritesAreUnauthorized(){
        assertEquals(401,req(HttpMethod.GET,path(ownPet.getId()),null,false).getStatusCode().value());
        assertEquals(401,req(HttpMethod.GET,"/api/user/pets/user/"+actor.getId(),null,false).getStatusCode().value());
        assertEquals(401,req(HttpMethod.POST,path(actor.getId()),List.of(payload()),false).getStatusCode().value());
        assertEquals(401,req(HttpMethod.PUT,path(ownPet.getId()),payload(),false).getStatusCode().value());
        assertEquals(401,req(HttpMethod.DELETE,path(ownPet.getId()),null,false).getStatusCode().value());
    }
    @Test void foreignPetReadsAndWritesAreForbidden(){
        assertEquals(403,req(HttpMethod.GET,"/api/user/pets/user/"+other.getId(),null,true).getStatusCode().value());
        assertEquals(403,req(HttpMethod.GET,path(otherPet.getId()),null,true).getStatusCode().value());
        assertEquals(403,req(HttpMethod.POST,path(other.getId()),List.of(payload()),true).getStatusCode().value());
        assertEquals(403,req(HttpMethod.PUT,path(otherPet.getId()),payload(),true).getStatusCode().value());
        assertEquals(403,req(HttpMethod.DELETE,path(otherPet.getId()),null,true).getStatusCode().value());
        assertEquals("Original synthetic pet",pets.findById(otherPet.getId()).orElseThrow().getName());
    }
    @Test void missingPetReturnsNotFound(){assertEquals(404,req(HttpMethod.GET,path(Long.MAX_VALUE),null,true).getStatusCode().value());}
    @Test void blankNameIsBadRequest(){var body=payload();body.put("name"," ");assertEquals(400,req(HttpMethod.POST,path(actor.getId()),List.of(body),true).getStatusCode().value());assertEquals(1,count());}
    @Test void futureBirthIsBadRequest(){var body=payload();body.put("birthDate",LocalDate.now().plusYears(1).toString());assertEquals(400,req(HttpMethod.PUT,path(ownPet.getId()),body,true).getStatusCode().value());assertEquals("Original synthetic pet",pets.findById(ownPet.getId()).orElseThrow().getName());}
    @Test void invalidGenderAndOverlongNotesAreBadRequest(){for(String field:List.of("gender","notes")){var body=payload();body.put(field,field.equals("gender")?"invalid":"x".repeat(256));assertEquals(400,req(HttpMethod.POST,path(actor.getId()),List.of(body),true).getStatusCode().value());}assertEquals(1,count());}
    @Test void invalidDateIsBadRequest(){var body=payload();body.put("birthDate","2020-02-30");assertEquals(400,req(HttpMethod.POST,path(actor.getId()),List.of(body),true).getStatusCode().value());}
    @Test void emptyOrNullElementBatchIsBadRequest(){assertEquals(400,req(HttpMethod.POST,path(actor.getId()),List.of(),true).getStatusCode().value());assertEquals(400,req(HttpMethod.POST,path(actor.getId()),Collections.singletonList(null),true).getStatusCode().value());assertEquals(1,count());}
    @Test void missingBreedRollsBackWholeBatch(){var missing=payload();missing.put("breedId",Long.MAX_VALUE);assertEquals(404,req(HttpMethod.POST,path(actor.getId()),List.of(payload(),missing),true).getStatusCode().value());assertEquals(1,count());}
    @Test void missingRequiredBreedIsBadRequest(){var body=payload();body.remove("breedId");assertEquals(400,req(HttpMethod.PUT,path(ownPet.getId()),body,true).getStatusCode().value());}
    @Test void typeLookupIncludesSyntheticBreed() throws Exception {var res=req(HttpMethod.GET,"/api/pet-types",null,false);assertEquals(200,res.getStatusCode().value());boolean found=false;for(var item:json.readTree(res.getBody()).path("data"))if(item.path("typeId").asLong()==type.getId()){found=true;assertEquals(breed.getId().longValue(),item.path("breeds").get(0).path("breedId").asLong());}assertTrue(found);}
    private ResponseEntity<String> upload(long petId){var headers=new HttpHeaders();headers.setBearerAuth(access);headers.setContentType(MediaType.MULTIPART_FORM_DATA);var parts=new LinkedMultiValueMap<String,Object>();parts.add("file",new ByteArrayResource(new byte[]{1,2,3}){@Override public String getFilename(){return "synthetic.png";}});return http.exchange("/api/pets/profile/files/upload?petId="+petId,HttpMethod.POST,new HttpEntity<>(parts,headers),String.class);}
    @Test void foreignFilesRejectedBeforeFtpService(){assertEquals(403,upload(otherPet.getId()).getStatusCode().value());assertEquals(403,req(HttpMethod.DELETE,"/api/pets/profile/files/delete?petId="+otherPet.getId(),null,true).getStatusCode().value());verifyNoInteractions(files);}
    @Test void ownFileEndpointsUseMockedServiceWithoutFtp() throws Exception {when(files.uploadPetImage(eq(ownPet.getId()),any())).thenReturn("http://127.0.0.1:1/synthetic.png");var res=upload(ownPet.getId());assertEquals(200,res.getStatusCode().value());assertTrue(json.readTree(res.getBody()).path("success").asBoolean());assertEquals(200,req(HttpMethod.DELETE,"/api/pets/profile/files/delete?petId="+ownPet.getId(),null,true).getStatusCode().value());verify(files).uploadPetImage(eq(ownPet.getId()),any());verify(files).deletePetImage(ownPet.getId());}
}
