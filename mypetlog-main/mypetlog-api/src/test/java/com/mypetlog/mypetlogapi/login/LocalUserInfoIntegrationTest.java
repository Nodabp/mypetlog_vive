package com.mypetlog.mypetlogapi.login;

import tools.jackson.databind.ObjectMapper;
import com.mypetlog.entity.embed.Address;
import com.mypetlog.entity.user.*;
import com.mypetlog.mypetlogapi.member.service.UserProfileFileService;
import com.mypetlog.mypetlogapi.repository.loginRepository.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.*;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.*;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.util.LinkedMultiValueMap;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.verifyNoInteractions;

@EnabledIfEnvironmentVariable(named="MYPETLOG_RUN_AUTH_TESTS", matches="true")
@org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties={"server.address=127.0.0.1","spring.jpa.hibernate.ddl-auto=validate"})
@ExtendWith(OutputCaptureExtension.class)
class LocalUserInfoIntegrationTest {
    static {
        if (!"jdbc:mysql://127.0.0.1:13306/mypetlog_integration".equals(System.getenv("SPRING_DATASOURCE_URL")))
            throw new IllegalStateException("User info tests require the dedicated local database");
    }
    @Autowired TestRestTemplate http;
    @Autowired ObjectMapper json;
    @Autowired UserAPIRepository users;
    @Autowired RoleRepository roles;
    @Autowired UserRoleRepository links;
    @Autowired UserAddressRepository addresses;
    @Autowired AuthTokenAPIRepository tokens;
    @Autowired PasswordEncoder encoder;
    @MockitoBean UserProfileFileService profileFiles;
    private Users actor, other;
    private Role role;
    private UserAddress actorAddress, otherAddress;
    private String password, access;
    private final List<String> sensitive=new ArrayList<>();

    @BeforeEach void fixture() throws Exception {
        String suffix=UUID.randomUUID().toString().replace("-", "");
        password="User-info-test!"+suffix;
        role=roles.saveAndFlush(Role.builder().code("INFO_IT_"+suffix).name("Synthetic info role").build());
        actor=createUser("info-"+suffix+"@example.invalid");
        other=createUser("info-other-"+suffix+"@example.invalid");
        actorAddress=createAddress(actor,"010-0000-0000");
        otherAddress=createAddress(other,"010-1111-1111");
        var login=request(HttpMethod.POST,"/api/auth/login",Map.of("username",actor.getEmail(),"password",password),false);
        assertEquals(200,login.getStatusCode().value());
        access=json.readTree(login.getBody()).path("data").path("accessToken").asText();
        assertFalse(access.isBlank()); sensitive.add(access);
        String cookie=login.getHeaders().getFirst(HttpHeaders.SET_COOKIE);
        assertNotNull(cookie); sensitive.add(cookie.substring("refreshToken=".length(),cookie.indexOf(';')));
    }
    private Users createUser(String email) {
        var user=users.saveAndFlush(Users.builder().email(email).nickname("info-original")
                .birthDate(java.time.LocalDate.of(2000,1,1)).passwordHash(encoder.encode(password)).enabled(true).locked(false).build());
        links.saveAndFlush(UserRole.builder().users(user).role(role).build()); return user;
    }
    private UserAddress createAddress(Users user,String phone) {
        return addresses.saveAndFlush(UserAddress.builder().user(user).receiverName("Synthetic User").receiverPhone(phone)
                .address(Address.builder().country("대한민국").state("합성도").city("테스트시").street("합성로 1").zipCode("00000").build()).isDefault(true).build());
    }
    @AfterEach void cleanup(CapturedOutput output) {
        try {
            assertFalse(output.getAll().contains(password),"Password leaked to log");
            for(String value:sensitive) assertFalse(output.getAll().contains(value),"Token leaked to log");
        } finally {
            for(Users user:Arrays.asList(actor,other)) if(user!=null) {
                tokens.deleteAll(tokens.findAllByUsers(user)); addresses.deleteAll(addresses.findByUserId(user.getId()));
                links.deleteAll(links.findByUsersId(user.getId())); users.deleteById(user.getId());
            }
            if(role!=null) roles.deleteById(role.getId());
        }
    }
    private ResponseEntity<String> request(HttpMethod method,String path,Object body,boolean authenticated) {
        var headers=new HttpHeaders(); headers.setContentType(MediaType.APPLICATION_JSON);
        if(authenticated)headers.setBearerAuth(access);
        return http.exchange(path,method,new HttpEntity<>(body,headers),String.class);
    }
    private Map<String,Object> update() {
        return new HashMap<>(Map.of("userId",actor.getId(),"nickname","info-updated","birthDate","2001-02-03"));
    }
    private void unchanged(Users user,String nickname) {
        assertEquals(nickname,users.findById(user.getId()).orElseThrow().getNickname());
    }
    @Test void ownerUpdatesAndRereadsProfileAndDefaultAddress() throws Exception {
        var body=update();body.put("receiverPhone","010-2222-2222");body.put("street","합성로 2, 검증호");
        assertEquals(200,request(HttpMethod.PUT,"/api/users",body,true).getStatusCode().value());
        var me=request(HttpMethod.GET,"/api/auth/me",null,true);
        assertEquals(200,me.getStatusCode().value());
        var user=json.readTree(me.getBody()).path("data").path("user");
        assertEquals("info-updated",user.path("nickname").asText());
        assertEquals("2001-02-03",user.path("birthDate").asText());assertFalse(user.has("passwordHash"));
        var response=request(HttpMethod.GET,"/api/user/addresses?userId="+actor.getId(),null,true);
        assertEquals(200,response.getStatusCode().value());
        var rows=json.readTree(response.getBody());assertEquals("010-2222-2222",rows.get(0).path("receiverPhone").asText());
        assertEquals("합성로 2, 검증호",rows.get(0).path("street").asText());
        unchanged(other,"info-original");
    }
    @Test void anonymousCannotReadPrivateAddresses() {
        for(String suffix:List.of("","/default"))
            assertEquals(401,request(HttpMethod.GET,"/api/user/addresses"+suffix+"?userId="+actor.getId(),null,false).getStatusCode().value());
    }
    @Test void cannotReadAnotherUsersAddresses() {
        for(String suffix:List.of("","/default"))
            assertEquals(403,request(HttpMethod.GET,"/api/user/addresses"+suffix+"?userId="+other.getId(),null,true).getStatusCode().value());
    }
    @Test void cannotUpdateAnotherUser() {
        var body=update();body.put("userId",other.getId());
        assertEquals(403,request(HttpMethod.PUT,"/api/users",body,true).getStatusCode().value());unchanged(other,"info-original");
    }
    @Test void anonymousCannotUpdateUser() {
        assertEquals(401,request(HttpMethod.PUT,"/api/users",update(),false).getStatusCode().value());unchanged(actor,"info-original");
    }
    @Test void nestedLegacyPayloadIsBadRequest() {
        assertEquals(400,request(HttpMethod.PUT,"/api/users",Map.of("user",update()),true).getStatusCode().value());unchanged(actor,"info-original");
    }
    @Test void blankNicknameIsBadRequest() {
        var body=update();body.put("nickname"," ");
        assertEquals(400,request(HttpMethod.PUT,"/api/users",body,true).getStatusCode().value());unchanged(actor,"info-original");
    }
    @Test void invalidDateRollsBackNicknameChange() {
        var body=update();body.put("birthDate","2001-02-30");
        assertEquals(400,request(HttpMethod.PUT,"/api/users",body,true).getStatusCode().value());unchanged(actor,"info-original");
    }
    @Test void emptyBirthDateClearsOptionalValue() {
        var body=update();body.put("birthDate","");
        assertEquals(200,request(HttpMethod.PUT,"/api/users",body,true).getStatusCode().value());
        assertNull(users.findById(actor.getId()).orElseThrow().getBirthDate());
    }
    @Test void invalidPhoneIsBadRequest() {
        var body=update();body.put("receiverPhone","incorrect");
        assertEquals(400,request(HttpMethod.PUT,"/api/users",body,true).getStatusCode().value());unchanged(actor,"info-original");
    }
    @Test void noAddressDoesNotBlockBasicProfileUpdate() {
        addresses.delete(actorAddress);
        assertEquals(200,request(HttpMethod.PUT,"/api/users",update(),true).getStatusCode().value());unchanged(actor,"info-updated");
    }
    @Test void missingAddressRollsBackRequestedAddressUpdate() {
        addresses.delete(actorAddress);var body=update();body.put("street","합성로 3");
        assertEquals(404,request(HttpMethod.PUT,"/api/users",body,true).getStatusCode().value());unchanged(actor,"info-original");
    }
    @Test void addressMutationsCannotUseAnotherUsersIdOrAddressId() {
        String base="/api/user/addresses";
        assertEquals(403,request(HttpMethod.POST,base+"?userId="+other.getId(),addressPayload(false),true).getStatusCode().value());
        assertEquals(403,request(HttpMethod.DELETE,base+"/"+otherAddress.getId()+"?userId="+other.getId(),null,true).getStatusCode().value());
        assertEquals(403,request(HttpMethod.PATCH,base+"/"+otherAddress.getId()+"/default?userId="+other.getId(),null,true).getStatusCode().value());
        assertEquals(404,request(HttpMethod.DELETE,base+"/"+otherAddress.getId()+"?userId="+actor.getId(),null,true).getStatusCode().value());
        assertTrue(addresses.existsById(otherAddress.getId()));
    }
    @Test void foreignProfileFilesAreRejectedBeforeFileService() {
        var headers=new HttpHeaders();headers.setBearerAuth(access);headers.setContentType(MediaType.MULTIPART_FORM_DATA);
        var parts=new LinkedMultiValueMap<String,Object>();
        parts.add("file",new ByteArrayResource(new byte[]{1,2,3}) { @Override public String getFilename(){return "synthetic.png";} });
        var upload=http.exchange("/api/members/profile/files/upload?userId="+other.getId(),HttpMethod.POST,new HttpEntity<>(parts,headers),String.class);
        assertEquals(403,upload.getStatusCode().value());
        assertEquals(403,request(HttpMethod.DELETE,"/api/members/profile/files/delete?userId="+other.getId(),null,true).getStatusCode().value());
        verifyNoInteractions(profileFiles);
    }

    private Map<String,Object> addressPayload(boolean makeDefault) {
        return new HashMap<>(Map.of("country","대한민국","state","합성도","city","테스트시",
                "street","배송합성로 10","zipCode","00010","receiverName","Synthetic Receiver",
                "receiverPhone","010-3333-3333","deliveryMemo","Synthetic memo","isDefault",makeDefault));
    }
    private String addressPath() {return "/api/user/addresses?userId="+actor.getId();}
    private void defaults(long id) {
        var rows=addresses.findByUserId(actor.getId());
        assertEquals(1,rows.stream().filter(row->Boolean.TRUE.equals(row.getIsDefault())).count());
        assertTrue(rows.stream().anyMatch(row->row.getId()==id && Boolean.TRUE.equals(row.getIsDefault())));
    }
    @Test void firstAddressAutomaticallyBecomesDefault() throws Exception {
        addresses.delete(actorAddress);
        assertEquals(200,request(HttpMethod.POST,addressPath(),addressPayload(false),true).getStatusCode().value());
        var rows=addresses.findByUserId(actor.getId());assertEquals(1,rows.size());defaults(rows.get(0).getId());
        var response=request(HttpMethod.GET,"/api/user/addresses/default?userId="+actor.getId(),null,true);
        assertEquals(200,response.getStatusCode().value());assertEquals(rows.get(0).getId(),json.readTree(response.getBody()).path("id").asLong());
    }
    @Test void additionalAddressDoesNotReplaceDefault() {
        assertEquals(200,request(HttpMethod.POST,addressPath(),addressPayload(false),true).getStatusCode().value());
        assertEquals(2,addresses.findByUserId(actor.getId()).size());defaults(actorAddress.getId());
    }
    @Test void explicitlyAddedDefaultReplacesOldDefault() {
        assertEquals(200,request(HttpMethod.POST,addressPath(),addressPayload(true),true).getStatusCode().value());
        var rows=addresses.findByUserId(actor.getId());assertEquals(2,rows.size());
        defaults(rows.stream().filter(row->!row.getId().equals(actorAddress.getId())).findFirst().orElseThrow().getId());
    }
    @Test void nullDefaultFlagIsStoredAsFalseWhenDefaultExists() {
        var body=addressPayload(false);body.put("isDefault",null);
        assertEquals(200,request(HttpMethod.POST,addressPath(),body,true).getStatusCode().value());defaults(actorAddress.getId());
        assertTrue(addresses.findByUserId(actor.getId()).stream().allMatch(row->row.getIsDefault()!=null));
    }
    @Test void repeatedDefaultPatchIsIdempotent() {
        var path="/api/user/addresses/"+actorAddress.getId()+"/default?userId="+actor.getId();
        for(int i=0;i<2;i++)assertEquals(200,request(HttpMethod.PATCH,path,null,true).getStatusCode().value());
        defaults(actorAddress.getId());
    }
    @Test void switchingDefaultKeepsExactlyOneAndDeletingOldAddressPersists() throws Exception {
        request(HttpMethod.POST,addressPath(),addressPayload(false),true);
        var added=addresses.findByUserId(actor.getId()).stream().filter(row->!row.getId().equals(actorAddress.getId())).findFirst().orElseThrow();
        assertEquals(200,request(HttpMethod.PATCH,"/api/user/addresses/"+added.getId()+"/default?userId="+actor.getId(),null,true).getStatusCode().value());
        defaults(added.getId());
        assertEquals(200,request(HttpMethod.DELETE,"/api/user/addresses/"+actorAddress.getId()+"?userId="+actor.getId(),null,true).getStatusCode().value());
        var response=request(HttpMethod.GET,addressPath(),null,true);assertEquals(1,json.readTree(response.getBody()).size());defaults(added.getId());
        assertEquals(404,request(HttpMethod.DELETE,"/api/user/addresses/"+actorAddress.getId()+"?userId="+actor.getId(),null,true).getStatusCode().value());
    }
    @Test void defaultAddressCannotBeDeleted() {
        assertEquals(400,request(HttpMethod.DELETE,"/api/user/addresses/"+actorAddress.getId()+"?userId="+actor.getId(),null,true).getStatusCode().value());
        assertTrue(addresses.existsById(actorAddress.getId()));defaults(actorAddress.getId());
    }
    @Test void invalidAddressFieldsLeaveExistingDefaultUnchanged() {
        for(String field:List.of("receiverName","receiverPhone","street","zipCode")) {
            var body=addressPayload(true);body.put(field,field.equals("receiverName")?" ":"invalid");
            if(field.equals("street"))body.put(field,"");
            assertEquals(400,request(HttpMethod.POST,addressPath(),body,true).getStatusCode().value());
            assertEquals(1,addresses.findByUserId(actor.getId()).size());defaults(actorAddress.getId());
        }
    }
    @Test void foreignAddressCannotBeSetDefaultUsingOwnUserId() {
        assertEquals(404,request(HttpMethod.PATCH,"/api/user/addresses/"+otherAddress.getId()+"/default?userId="+actor.getId(),null,true).getStatusCode().value());
        defaults(actorAddress.getId());assertTrue(addresses.findById(otherAddress.getId()).orElseThrow().getIsDefault());
    }
    @Test void anonymousAddressMutationsAreRejected() {
        assertEquals(401,request(HttpMethod.POST,addressPath(),addressPayload(false),false).getStatusCode().value());
        assertEquals(401,request(HttpMethod.PATCH,"/api/user/addresses/"+actorAddress.getId()+"/default?userId="+actor.getId(),null,false).getStatusCode().value());
        assertEquals(401,request(HttpMethod.DELETE,"/api/user/addresses/"+actorAddress.getId()+"?userId="+actor.getId(),null,false).getStatusCode().value());
        defaults(actorAddress.getId());
    }
}
