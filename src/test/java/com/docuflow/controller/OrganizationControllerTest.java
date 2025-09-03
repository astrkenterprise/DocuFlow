package com.docuflow.controller;

import com.docuflow.model.Organization;
import com.docuflow.repository.OrganizationRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import com.docuflow.config.TestSecurityConfig;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Arrays;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(OrganizationController.class)
@Import(TestSecurityConfig.class)
@ActiveProfiles("test")
class OrganizationControllerTest {
    
    @Autowired
    private MockMvc mockMvc;
    
    @MockBean
    private OrganizationRepository organizationRepository;
    
    @Autowired
    private ObjectMapper objectMapper;
    
    @Test
    @WithMockUser
    void testGetAllOrganizations() throws Exception {
        Organization org1 = new Organization();
        org1.setId(1L);
        org1.setName("Test Org 1");
        org1.setDescription("Test Description 1");
        
        Organization org2 = new Organization();
        org2.setId(2L);
        org2.setName("Test Org 2");
        org2.setDescription("Test Description 2");
        
        when(organizationRepository.findAll()).thenReturn(Arrays.asList(org1, org2));
        
        mockMvc.perform(get("/organizations")
                .with(httpBasic("admin", "admin123")))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$[0].name").value("Test Org 1"))
                .andExpect(jsonPath("$[1].name").value("Test Org 2"));
    }
    
    @Test
    @WithMockUser
    void testGetOrganizationById() throws Exception {
        Organization org = new Organization();
        org.setId(1L);
        org.setName("Test Org");
        org.setDescription("Test Description");
        
        when(organizationRepository.findByIdWithRepositories(1L)).thenReturn(Optional.of(org));
        
        mockMvc.perform(get("/organizations/1")
                .with(httpBasic("admin", "admin123")))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.name").value("Test Org"))
                .andExpect(jsonPath("$.description").value("Test Description"));
    }
    
    @Test
    @WithMockUser
    void testCreateOrganization() throws Exception {
        Organization org = new Organization();
        org.setName("New Org");
        org.setDescription("New Description");
        
        Organization savedOrg = new Organization();
        savedOrg.setId(1L);
        savedOrg.setName("New Org");
        savedOrg.setDescription("New Description");
        
        when(organizationRepository.existsByName("New Org")).thenReturn(false);
        when(organizationRepository.save(any(Organization.class))).thenReturn(savedOrg);
        
        mockMvc.perform(post("/organizations")
                .with(httpBasic("admin", "admin123"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(org)))
                .andExpect(status().isCreated())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.name").value("New Org"));
    }
    
    @Test
    @WithMockUser
    void testGetOrganizationNotFound() throws Exception {
        when(organizationRepository.findByIdWithRepositories(999L)).thenReturn(Optional.empty());
        
        mockMvc.perform(get("/organizations/999")
                .with(httpBasic("admin", "admin123")))
                .andExpect(status().isNotFound());
    }
}