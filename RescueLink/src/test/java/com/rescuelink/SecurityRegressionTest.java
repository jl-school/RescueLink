package com.rescuelink;

import com.rescuelink.dao.ActivityLogDao;
import com.rescuelink.dao.DatabaseInitializer;
import com.rescuelink.dao.UserDao;
import com.rescuelink.dao.ResponseDao;
import com.rescuelink.dao.EvacuationDao;
import com.rescuelink.dao.ReliefDao;
import com.rescuelink.dao.ReportDao;
import com.rescuelink.model.AccountStatus;
import com.rescuelink.model.Role;
import com.rescuelink.model.User;
import com.rescuelink.model.SystemReport;
import com.rescuelink.service.AuthException;
import com.rescuelink.service.UserService;
import com.rescuelink.service.ResponseService;
import com.rescuelink.service.EvacuationService;
import com.rescuelink.service.ReliefService;
import com.rescuelink.service.ReportService;
import com.rescuelink.util.PasswordHasher;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.Statement;
import java.nio.file.Files;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;

import static org.junit.jupiter.api.Assertions.*;

class SecurityRegressionTest {
    @TempDir Path tempDir;
    private UserDao users;
    private ActivityLogDao logs;
    private UserService service;
    private ResponseService response;
    private EvacuationService evacuation;
    private ReliefService relief;

    @BeforeEach
    void setUp() {
        System.setProperty("rescuelink.database.url", "jdbc:sqlite:" + tempDir.resolve("test.db"));
        DatabaseInitializer.initialize();
        users = new UserDao();
        logs = new ActivityLogDao();
        service = new UserService(users, logs);
        response = new ResponseService(new ResponseDao());
        evacuation = new EvacuationService(new EvacuationDao());
        relief = new ReliefService(new ReliefDao());
    }

    @AfterEach
    void tearDown() {
        System.clearProperty("rescuelink.database.url");
    }

    @Test
    void publicRegistrationCannotCreateAdministrator() {
        assertThrows(AuthException.class,
                () -> service.register("Attacker User", "attacker", "Strongpass1", Role.ADMINISTRATOR, null));
        assertTrue(service.needsFirstAdministrator());
    }

    @Test
    void firstRunSetupCannotBeReopenedAfterAdministratorDeactivation() throws AuthException {
        User admin = service.createFirstAdministrator("Admin User", "admin1", "Strongpass1", null);
        service.register("Second Admin", "admin2", "Strongpass2", Role.RESIDENT, null);
        User pending = users.findByUsername("admin2").orElseThrow();
        service.updateUserRoleAndStatus(admin, pending.userId(), "ADMINISTRATOR", "ACTIVE");
        User secondAdmin = users.findByUsername("admin2").orElseThrow();
        service.deactivateAccount(admin, secondAdmin.userId());

        assertFalse(service.needsFirstAdministrator());
        assertThrows(AuthException.class,
                () -> service.createFirstAdministrator("Attacker", "attacker", "Strongpass3", null));
    }

    @Test
    void lastActiveAdministratorCannotBeDeactivatedOrDemoted() throws AuthException {
        User admin = service.createFirstAdministrator("Admin User", "admin1", "Strongpass1", null);
        assertThrows(IllegalStateException.class, () -> service.deactivateAccount(admin, admin.userId()));
        assertThrows(IllegalStateException.class,
                () -> service.updateUserRoleAndStatus(admin, admin.userId(), "RESIDENT", "ACTIVE"));
        assertEquals(AccountStatus.ACTIVE, users.findByUsername("admin1").orElseThrow().accountStatus());
    }

    @Test
    void loginRequiresApprovalAndAuditLogsAuthentication() throws AuthException {
        User admin = service.createFirstAdministrator("Admin User", "admin1", "Strongpass1", null);
        User resident = service.register("Resident User", "resident1", "Strongpass2", Role.RESIDENT, null);
        assertThrows(AuthException.class, () -> service.login("resident1", "Strongpass2"));
        service.approveUser(admin, resident.userId());
        User loggedIn = service.login("resident1", "Strongpass2");
        assertEquals(resident.userId(), loggedIn.userId());
        assertTrue(logs.getAllLogs(admin).stream().anyMatch(e -> "LOGIN".equals(e.actionType())));
    }

    @Test
    void malformedStoredPasswordHashesFailQuickly() {
        assertFalse(PasswordHasher.verify("password", "pbkdf2_sha256$2147483647$YWFhYWFhYWFhYWFhYWFhYQ==$AA=="));
        assertFalse(PasswordHasher.verify("password", "pbkdf2_sha256$600000$YQ==$AA=="));
    }

    @Test
    void householdValidationPermissionAndAuditAreEnforced() throws AuthException {
        User admin=service.createFirstAdministrator("Admin User","admin1","Strongpass1",null);
        User resident=service.register("Resident User","resident1","Strongpass2",Role.RESIDENT,null);
        service.approveUser(admin,resident.userId());resident=users.findByUsername("resident1").orElseThrow();
        User finalResident=resident;
        assertThrows(IllegalArgumentException.class,()->response.registerHousehold(admin,"","Somewhere",null,2,0,0,0,0,"LOW",finalResident.userId()));
        int household=response.registerHousehold(admin,"Resident One","Purok 1",null,3,1,0,1,0,"HIGH",resident.userId());
        assertTrue(logs.getAllLogs(admin).stream().anyMatch(e->"HOUSEHOLD_CREATED".equals(e.actionType())));
        User residentActor=resident;
        assertThrows(com.rescuelink.model.AccessDeniedException.class,()->response.registerHousehold(residentActor,"Other","Purok 2",null,1,0,0,0,0,"LOW",null));
        assertTrue(household>0);
    }

    @Test
    void residentsCanOnlyRequestForLinkedHouseholdAndOnlySeeOwnRequests() throws AuthException {
        User admin=service.createFirstAdministrator("Admin User","admin1","Strongpass1",null);
        User resident=service.register("Resident User","resident1","Strongpass2",Role.RESIDENT,null);
        service.approveUser(admin,resident.userId());resident=users.findByUsername("resident1").orElseThrow();
        User other=service.register("Other User","other1","Strongpass3",Role.RESIDENT,null);service.approveUser(admin,other.userId());other=users.findByUsername("other1").orElseThrow();
        int home=response.registerHousehold(admin,"Resident One","Purok 1",null,2,0,0,0,0,"LOW",resident.userId());
        int otherHome=response.registerHousehold(admin,"Other One","Purok 2",null,1,0,0,0,0,"LOW",other.userId());
        int request=response.submitRequest(resident,home,null,"WATER","HIGH","Drinking water");
        User residentActor=resident;
        assertThrows(com.rescuelink.model.AccessDeniedException.class,()->response.submitRequest(residentActor,otherHome,null,"FOOD","MEDIUM",null));
        assertEquals(1,response.requests(resident).size());
        assertEquals(request,response.requests(resident).get(0).requestId());
        assertTrue(logs.getAllLogs(admin).stream().anyMatch(e->"REQUEST_CREATED".equals(e.actionType())));
    }

    @Test
    void incidentAndRequestUpdatesAreAuditedAndResidentCannotUpdate() throws AuthException {
        User admin=service.createFirstAdministrator("Admin User","admin1","Strongpass1",null);
        User resident=service.register("Resident User","resident1","Strongpass2",Role.RESIDENT,null);service.approveUser(admin,resident.userId());resident=users.findByUsername("resident1").orElseThrow();
        int home=response.registerHousehold(admin,"Resident One","Purok 1",null,1,0,0,0,0,"LOW",resident.userId());
        int incident=response.reportIncident(admin,"FLOOD","Purok 1","Rising water");
        int request=response.submitRequest(resident,home,incident,"RESCUE","CRITICAL",null);
        response.updateIncident(admin,incident,"IN_PROGRESS",null,"Team dispatched");
        response.updateRequest(admin,request,"IN_PROGRESS","CRITICAL","Responding");
        User residentActor=resident;
        assertThrows(com.rescuelink.model.AccessDeniedException.class,()->response.updateRequest(residentActor,request,"FULFILLED","LOW",null));
        var actions=logs.getAllLogs(admin).stream().map(e->e.actionType()).toList();
        assertTrue(actions.contains("INCIDENT_CREATED"));assertTrue(actions.contains("INCIDENT_UPDATED"));assertTrue(actions.contains("REQUEST_UPDATED"));
    }

    @Test
    void capacityIsEnforcedAtomicallyAndOccupancyAudited() throws AuthException {
        User admin=service.createFirstAdministrator("Admin User","admin1","Strongpass1",null);
        int household=response.registerHousehold(admin,"Family Head","Purok 1",null,4,0,0,0,0,"LOW",null);
        int center=evacuation.createCenter(admin,"Town Hall","Main Road",3,null);
        int record=evacuation.checkIn(admin,household,center,3);
        assertThrows(IllegalStateException.class,()->evacuation.checkIn(admin,household,center,1));
        assertEquals(3,evacuation.centers(admin).get(0).currentOccupancy());
        evacuation.checkOut(admin,record);
        assertEquals(0,evacuation.centers(admin).get(0).currentOccupancy());
        var actions=logs.getAllLogs(admin).stream().map(e->e.actionType()).toList();
        assertTrue(actions.contains("EVACUEE_CHECKED_IN"));assertTrue(actions.contains("EVACUEE_CHECKED_OUT"));
    }

    @Test
    void evacuationManagementRequiresPermissionAndCenterCannotCloseForCheckIn() throws AuthException {
        User admin=service.createFirstAdministrator("Admin User","admin1","Strongpass1",null);
        User resident=service.register("Resident User","resident1","Strongpass2",Role.RESIDENT,null);service.approveUser(admin,resident.userId());resident=users.findByUsername("resident1").orElseThrow();
        User residentActor=resident;
        assertThrows(com.rescuelink.model.AccessDeniedException.class,()->evacuation.createCenter(residentActor,"Shelter","Road",10,null));
        int home=response.registerHousehold(admin,"Family Head","Purok 1",null,2,0,0,0,0,"LOW",null);
        int center=evacuation.createCenter(admin,"Shelter","Road",10,null);
        evacuation.updateCenter(admin,center,"Shelter","Road",10,"CLOSED",null);
        assertThrows(IllegalStateException.class,()->evacuation.checkIn(admin,home,center,1));
        assertThrows(IllegalArgumentException.class,()->evacuation.updateCenter(admin,center,"Shelter","Road",0,"OPEN",null));
    }

    @Test
    void evacuationAndReliefPermissionsMatchProposalRoles() throws AuthException {
        User admin=service.createFirstAdministrator("Admin User","admin1","Strongpass1",null);
        User responderPending=service.register("Responder User","responder1","Strongpass2",Role.RESIDENT,null);
        User reliefPending=service.register("Relief User","relief1","Strongpass3",Role.RESIDENT,null);
        service.updateUserRoleAndStatus(admin,responderPending.userId(),"RESPONSE_PERSONNEL","ACTIVE");
        service.updateUserRoleAndStatus(admin,reliefPending.userId(),"RELIEF_COORDINATOR","ACTIVE");
        User responder=users.findByUsername("responder1").orElseThrow();
        User coordinator=users.findByUsername("relief1").orElseThrow();
        int household=response.registerHousehold(admin,"Family Head","Purok 1",null,2,0,0,0,0,"LOW",null);
        int center=evacuation.createCenter(admin,"Town Hall","Main Road",10,null);

        assertTrue(responder.hasPermission(com.rescuelink.model.Permission.VIEW_EVACUATION));
        assertFalse(responder.hasPermission(com.rescuelink.model.Permission.MANAGE_EVACUATION));
        assertEquals(1,evacuation.centers(responder).size());
        assertThrows(com.rescuelink.model.AccessDeniedException.class,
                ()->evacuation.createCenter(responder,"Second Center","North Road",10,null));
        assertThrows(com.rescuelink.model.AccessDeniedException.class,
                ()->evacuation.updateCenter(responder,center,"Town Hall","Main Road",10,"CLOSED",null));
        assertThrows(com.rescuelink.model.AccessDeniedException.class,
                ()->evacuation.checkIn(responder,household,center,1));

        assertTrue(coordinator.hasPermission(com.rescuelink.model.Permission.MANAGE_INVENTORY));
        assertFalse(coordinator.hasPermission(com.rescuelink.model.Permission.VIEW_EVACUATION));
        assertThrows(com.rescuelink.model.AccessDeniedException.class,()->evacuation.centers(coordinator));
        assertThrows(com.rescuelink.model.AccessDeniedException.class,()->evacuation.activeRecords(coordinator));
        assertTrue(relief.items(coordinator).isEmpty());
    }

    @Test
    void existingHouseholdSchemaIsMigratedWithoutDroppingData() throws Exception {
        Path legacy=tempDir.resolve("legacy.db");
        try(var c=DriverManager.getConnection("jdbc:sqlite:"+legacy);Statement s=c.createStatement()){
            s.execute("CREATE TABLE Households(household_id INTEGER PRIMARY KEY, head_name TEXT NOT NULL)");
            s.execute("INSERT INTO Households(head_name) VALUES('Legacy Household')");
        }
        System.setProperty("rescuelink.database.url","jdbc:sqlite:"+legacy);
        DatabaseInitializer.initialize();
        try(var c=DriverManager.getConnection("jdbc:sqlite:"+legacy);Statement s=c.createStatement();var r=s.executeQuery("SELECT head_name,resident_user_id FROM Households")){
            assertTrue(r.next());assertEquals("Legacy Household",r.getString(1));assertNull(r.getObject(2));
        }
    }

    @Test
    void stockReceiptsAndDistributionsAreAtomicAndAudited() throws AuthException {
        User admin=service.createFirstAdministrator("Admin User","admin1","Strongpass1",null);
        int home=response.registerHousehold(admin,"Family Head","Purok 1",null,4,0,0,0,0,"LOW",null);
        int item=relief.createItem(admin,"Rice","Food","sacks",2);
        int receipt=relief.receive(admin,item,10,null,"Community donation");
        assertEquals(10,relief.items(admin).get(0).currentQuantity());
        int distribution=relief.distribute(admin,item,4,home,null,null,"Family relief pack");
        assertEquals(6,relief.items(admin).get(0).currentQuantity());
        assertThrows(IllegalStateException.class,()->relief.distribute(admin,item,7,home,null,null,null));
        assertEquals(6,relief.items(admin).get(0).currentQuantity());
        assertTrue(receipt>0&&distribution>0);
        var actions=logs.getAllLogs(admin).stream().map(e->e.actionType()).toList();
        assertTrue(actions.contains("RELIEF_ITEM_CREATED"));assertTrue(actions.contains("RELIEF_RECEIVED"));assertTrue(actions.contains("RELIEF_DISTRIBUTED"));
        assertEquals(2,relief.history(admin).size());
    }

    @Test
    void onlyReliefRolesCanChangeInventoryAndDistributionRequiresOneDestination() throws AuthException {
        User admin=service.createFirstAdministrator("Admin User","admin1","Strongpass1",null);
        User resident=service.register("Resident User","resident1","Strongpass2",Role.RESIDENT,null);service.approveUser(admin,resident.userId());resident=users.findByUsername("resident1").orElseThrow();
        User residentActor=resident;
        assertThrows(com.rescuelink.model.AccessDeniedException.class,()->relief.createItem(residentActor,"Water","Water","cases",0));
        int item=relief.createItem(admin,"Water","Water","cases",0);
        relief.receive(admin,item,3,null,null);
        assertThrows(IllegalArgumentException.class,()->relief.distribute(admin,item,1,null,null,null,null));
        assertThrows(IllegalArgumentException.class,()->relief.distribute(admin,item,1,1,1,null,null));
        assertThrows(IllegalArgumentException.class,()->relief.receive(admin,item,0,null,null));
        assertEquals(3,relief.items(admin).get(0).currentQuantity());
    }

    @Test
    void proposalReportsSummarizeInventoryHouseholdsAndOccupancy() throws AuthException {
        User admin=service.createFirstAdministrator("Admin User","admin1","Strongpass1",null);
        int home=response.registerHousehold(admin,"Family Head","Purok 1",null,4,1,0,2,0,"HIGH",null);
        int incident=response.reportIncident(admin,"FLOOD","Purok 1","Water rising");
        int item=relief.createItem(admin,"Rice","Food","sacks",2);
        relief.receive(admin,item,10,incident,"Donation");relief.distribute(admin,item,3,home,null,incident,null);
        int center=evacuation.createCenter(admin,"Town Hall","Purok 1",10,null);evacuation.checkIn(admin,home,center,2);
        ReportService rs=new ReportService(new ReportDao(),tempDir.resolve("exports"));
        SystemReport dash=rs.dashboard(admin),a=rs.incidentRelief(admin),b=rs.householdEvacuation(admin);
        assertTrue(dash.sections().stream().anyMatch(s->s.title().equals("Low-stock alerts")));
        assertEquals("7",a.sections().get(1).rows().get(0).get(3));
        assertTrue(b.sections().get(1).rows().stream().anyMatch(row->row.get(0).equals("SERVED")&&row.get(1).equals("1")));
        assertEquals("2",b.sections().get(2).rows().get(0).get(2));
        assertEquals("Admin User",a.generatedBy());
    }

    @Test
    void reportExportsIncludeMetadataGuardCsvFormulasAndAreAudited() throws Exception {
        User admin=service.createFirstAdministrator("Admin User","admin1","Strongpass1",null);
        response.reportIncident(admin,"FLOOD"," =1+1","Injected location");
        ReportService rs=new ReportService(new ReportDao(),tempDir.resolve("exports"));
        SystemReport report=rs.incidentRelief(admin);
        var csv=rs.export(admin,report,"CSV");String csvText=Files.readString(csv);
        assertTrue(csvText.contains("Generated by"));assertTrue(csvText.contains("'=1+1"));
        var pdf=rs.export(admin,report,"PDF");
        try(var doc=Loader.loadPDF(pdf.toFile())){String content=new PDFTextStripper().getText(doc);assertTrue(content.contains("Generated by: Admin User"));assertTrue(content.contains("Disaster Incident and Relief Distribution Summary"));}
        long exports=logs.getAllLogs(admin).stream().filter(e->"REPORT_EXPORTED".equals(e.actionType())).count();assertEquals(2,exports);
    }

    @Test
    void reportPermissionsAndFormatValidationAreEnforced() throws AuthException {
        User admin=service.createFirstAdministrator("Admin User","admin1","Strongpass1",null);
        User resident=service.register("Resident User","resident1","Strongpass2",Role.RESIDENT,null);service.approveUser(admin,resident.userId());resident=users.findByUsername("resident1").orElseThrow();
        ReportService rs=new ReportService(new ReportDao(),tempDir.resolve("exports"));User residentActor=resident;
        assertThrows(com.rescuelink.model.AccessDeniedException.class,()->rs.dashboard(residentActor));
        assertThrows(com.rescuelink.model.AccessDeniedException.class,()->rs.incidentRelief(residentActor));
        assertThrows(IllegalArgumentException.class,()->rs.export(admin,rs.incidentRelief(admin),"xlsx"));
    }

    @Test
    void householdAndIncidentFiltersAndAssignmentsWork() throws AuthException {
        User admin=service.createFirstAdministrator("Admin User","admin1","Strongpass1",null);
        User pending=service.register("Responder User","resp1","Strongpass2",Role.RESIDENT,null);
        service.updateUserRoleAndStatus(admin,pending.userId(),"RESPONSE_PERSONNEL","ACTIVE");
        User responder=users.findByUsername("resp1").orElseThrow();
        int house=response.registerHousehold(admin,"Family Head","Purok 4",null,3,1,0,1,0,"HIGH",null);
        assertEquals(1,response.searchHouseholds(responder,"Purok 4","HIGH").size());
        response.updateHousehold(admin,house,"Family Head","Purok 5",null,3,1,0,1,0,"MODERATE",null);
        assertTrue(response.searchHouseholds(admin,"Purok 4",null).isEmpty());
        int incident=response.reportIncident(responder,"FLOOD","HIGH","Purok 5","Water rising");
        response.updateIncident(responder,incident,"IN_PROGRESS","CRITICAL",responder.userId(),"Responding");
        String today=java.time.LocalDate.now().toString();
        assertEquals(1,response.searchIncidents(responder,today,today,"Purok 5","FLOOD","IN_PROGRESS").size());
        assertEquals("CRITICAL",response.incidents(responder).get(0).priority());
        assertThrows(IllegalArgumentException.class,()->response.searchIncidents(responder,"2026-12-02","2026-12-01",null,null,null));
        assertTrue(logs.getAllLogs(admin).stream().anyMatch(e->"HOUSEHOLD_UPDATED".equals(e.actionType())));
        assertTrue(logs.getAllLogs(admin).stream().anyMatch(e->"INCIDENT_UPDATED".equals(e.actionType())));
    }

    @Test
    void userCanUpdateOwnProfileAndChangeIsAudited() throws AuthException {
        User admin=service.createFirstAdministrator("Admin User","admin1","Strongpass1",null);
        service.updateProfile(admin,"Updated Admin","555-0100");
        User updated=users.findByUsername("admin1").orElseThrow();
        assertEquals("Updated Admin",updated.fullName());assertEquals("555-0100",updated.contactDetails());
        assertTrue(logs.getAllLogs(updated).stream().anyMatch(e->"PROFILE_UPDATED".equals(e.actionType())));
        assertThrows(AuthException.class,()->service.updateProfile(updated,"x",""));
    }
}
