package com.divudi.ejb;

import com.divudi.core.entity.lab.Antibiotic;
import com.divudi.core.entity.lab.PatientReport;
import com.divudi.core.entity.lab.PatientReportItemValue;
import com.divudi.core.entity.lab.ReportItem;
import com.divudi.core.entity.lab.Investigation;
import com.divudi.core.entity.lab.PatientInvestigation;
import com.divudi.core.entity.Patient;
import com.divudi.core.entity.PatientEncounter;
import com.divudi.core.entity.lab.InvestigationItem;
import com.divudi.core.data.InvestigationItemType;
import com.divudi.core.data.InvestigationItemValueType;
import com.divudi.core.facade.InvestigationFacade;
import com.divudi.core.facade.InvestigationItemFacade;
import com.divudi.core.facade.PatientReportItemValueFacade;
import com.divudi.core.facade.AntibioticFacade;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

public class PatientReportBeanTest {

    private static class MockPatientReportItemValueFacade extends PatientReportItemValueFacade {
        private int createCount = 0;
        private int batchCreateCount = 0;
        private List<PatientReportItemValue> allCreated = new ArrayList<>();

        @Override
        public void create(PatientReportItemValue entity) {
            createCount++;
            allCreated.add(entity);
        }

        @Override
        public void batchCreate(List<PatientReportItemValue> entities) {
            batchCreateCount++;
            allCreated.addAll(entities);
        }

        @Override
        public PatientReportItemValue findFirstByJpql(String jpql, Map m) {
            return null;
        }

        @Override
        public PatientReportItemValue findFirstByJpql(String jpql) {
            return null;
        }
    }

    private static class MockAntibioticFacade extends AntibioticFacade {
        @Override
        public List findByJpql(String jpql) {
            return new ArrayList();
        }
    }

    private static class MockPatientReportFacade extends com.divudi.core.facade.PatientReportFacade {
        public PatientReport mockReport;
        public int createCount = 0;
        public PatientReport lastCreatedReport = null;

        @Override
        public PatientReport findFirstByJpql(String jpql) {
            return mockReport;
        }

        @Override
        public PatientReport findFirstByJpql(String jpql, Map<String, Object> parameters) {
            return mockReport;
        }

        @Override
        public void create(PatientReport entity) {
            createCount++;
            lastCreatedReport = entity;
        }
    }

    private static class TestInvestigation extends Investigation {
        private List<InvestigationItem> customReportItems = new ArrayList<>();

        @Override
        public List<InvestigationItem> getReportItems() {
            return customReportItems;
        }

        public void setCustomReportItems(List<InvestigationItem> reportItems) {
            this.customReportItems = reportItems;
        }
    }

    @Test
    public void testPatientReportFromPatientIx_nullInput() {
        PatientReportBean bean = new PatientReportBean();
        assertNull(bean.patientReportFromPatientIx(null));
    }

    @Test
    public void testPatientReportFromPatientIx_nullId() {
        PatientReportBean bean = new PatientReportBean();
        PatientInvestigation pi = new PatientInvestigation();
        pi.setId(null);
        assertNull(bean.patientReportFromPatientIx(pi));
    }

    @Test
    public void testPatientReportFromPatientIx_zeroId() {
        PatientReportBean bean = new PatientReportBean();
        PatientInvestigation pi = new PatientInvestigation();
        pi.setId(0L);
        assertNull(bean.patientReportFromPatientIx(pi));
    }

    @Test
    public void testPatientReportFromPatientIx_existingReport() {
        PatientReportBean bean = new PatientReportBean();
        MockPatientReportFacade facade = new MockPatientReportFacade();
        bean.setPrFacade(facade);

        PatientReport mockReport = new PatientReport();
        facade.mockReport = mockReport;

        PatientInvestigation pi = new PatientInvestigation();
        pi.setId(1L);

        PatientReport result = bean.patientReportFromPatientIx(pi);
        assertEquals(mockReport, result);
        assertEquals(0, facade.createCount);
    }

    @Test
    public void testPatientReportFromPatientIx_createNewReport() {
        PatientReportBean bean = new PatientReportBean();
        MockPatientReportFacade facade = new MockPatientReportFacade();
        bean.setPrFacade(facade);
        facade.mockReport = null;

        PatientInvestigation pi = new PatientInvestigation();
        pi.setId(1L);
        Investigation ix = new Investigation();
        pi.setInvestigation(ix);

        PatientReport result = bean.patientReportFromPatientIx(pi);

        assertNotNull(result);
        assertEquals(1, facade.createCount);
        assertEquals(facade.lastCreatedReport, result);
        assertEquals(ix, result.getItem());
        assertEquals(pi, result.getPatientInvestigation());
        assertNotNull(result.getCreatedAt());
    }

    @Test
    public void testAddMicrobiologyReportItemValuesForReport_createsValues() {
        PatientReportBean bean = new PatientReportBean();
        MockPatientReportItemValueFacade facade = new MockPatientReportItemValueFacade();
        MockAntibioticFacade antibioticFacade = new MockAntibioticFacade();
        bean.setPtRivFacade(facade);
        bean.antibioticFacade = antibioticFacade;

        PatientReport report = new PatientReport();
        TestInvestigation inv = new TestInvestigation();
        report.setItem(inv);

        PatientInvestigation pi = new PatientInvestigation();
        pi.setPatient(new Patient());
        pi.setEncounter(new PatientEncounter());
        report.setPatientInvestigation(pi);

        List<InvestigationItem> items = new ArrayList<>();
        for (int i=0; i<1000; i++) {
            InvestigationItem item = new InvestigationItem();
            item.setIxItemType(InvestigationItemType.Value);
            item.setIxItemValueType(InvestigationItemValueType.Memo);
            item.setRetired(false);
            items.add(item);
        }
        inv.setCustomReportItems(items);

        long startTime = System.currentTimeMillis();
        bean.addMicrobiologyReportItemValuesForReport(report);
        long endTime = System.currentTimeMillis();

        System.out.println("Time taken: " + (endTime - startTime) + "ms");
        System.out.println("createCount: " + facade.createCount);
        System.out.println("batchCreateCount: " + facade.batchCreateCount);

        assertEquals(0, facade.createCount);
        assertEquals(1, facade.batchCreateCount);
        assertEquals(1000, facade.allCreated.size());
    }

    @Test
    public void testPerformance() {
        PatientReportBean bean = new PatientReportBean() {
            @Override
            public PatientReportItemValueFacade getPtRivFacade() {
                return new PatientReportItemValueFacade() {
                    int idCounter = 1;
                    @Override
                    public void create(PatientReportItemValue entity) {
                        try { Thread.sleep(1); } catch (Exception e) {}
                        entity.setId((long) idCounter++);
                    }
                    @Override
                    public void batchCreate(List<PatientReportItemValue> entities) {
                        try { Thread.sleep(1); } catch (Exception e) {}
                        for (PatientReportItemValue entity : entities) {
                            entity.setId((long) idCounter++);
                        }
                    }
                    @Override
                    public PatientReportItemValue findFirstByJpql(String jpql) {
                        return null;
                    }
                };
            }
        };

        PatientReport ptReport = new PatientReport();
        ptReport.setId(0L);

        PatientInvestigation pi = new PatientInvestigation();
        Patient p = new Patient();
        pi.setPatient(p);
        PatientEncounter pe = new PatientEncounter();
        pi.setEncounter(pe);
        ptReport.setPatientInvestigation(pi);

        Investigation inv = new Investigation();
        List<ReportItem> items = new ArrayList<>();

        for (int i = 0; i < 50; i++) {
            InvestigationItem item = new InvestigationItem();
            item.setIxItemType(InvestigationItemType.Value);
            item.setIxItemValueType(InvestigationItemValueType.Varchar);
            items.add(item);
        }

        try {
            java.lang.reflect.Field field = com.divudi.core.entity.lab.Investigation.class.getSuperclass().getDeclaredField("reportItems");
            field.setAccessible(true);
            field.set(inv, items);
        } catch (Exception e) {
            System.out.println("Could not use reflection, but tests run.");
        }

        ptReport.setItem(inv);
        ptReport.setPatientReportItemValues(new ArrayList<>());

        long start = System.currentTimeMillis();
        bean.addPatientReportItemValuesForTemplateReport(ptReport);
        long end = System.currentTimeMillis();

        System.out.println("Time taken: " + (end - start) + "ms");
        System.out.println("Compared to simulated linear insert cost of ~1000ms");
        assertEquals(50, ptReport.getPatientReportItemValues().size());
    }

    private PatientReportBean patientReportBean;
    private StubInvestigationItemFacade stubIiFacade;
    private StubInvestigationFacade stubIxFacade;

    static class StubInvestigationItemFacade extends InvestigationItemFacade {
        InvestigationItem existingItem;
        InvestigationItem createdItem;
        int createCount = 0;

        @Override
        public InvestigationItem findFirstByJpql(String jpql, Map<String, Object> parameters) {
            return existingItem;
        }

        @Override
        public void create(InvestigationItem entity) {
            this.createdItem = entity;
            this.createCount++;
        }
    }

    static class StubInvestigationFacade extends InvestigationFacade {
        int editCount = 0;

        @Override
        public void edit(Investigation entity) {
            this.editCount++;
        }
    }

    @BeforeEach
    void setUp() {
        patientReportBean = new PatientReportBean();
        stubIiFacade = new StubInvestigationItemFacade();
        stubIxFacade = new StubInvestigationFacade();
        patientReportBean.iiFacade = stubIiFacade;
        patientReportBean.setIxFacade(stubIxFacade);
    }

    @Test
    void investigationItemForAntibiotic_whenNotFound_createsWithoutMutatingInvestigationMaster() {
        Antibiotic a = new Antibiotic();
        a.setName("Amoxicillin");

        Investigation ix = new Investigation();
        ix.setName("Culture and Sensitivity");

        InvestigationItem result = patientReportBean.investigationItemForAntibiotic(a, ix);

        assertNotNull(result);
        assertEquals("Amoxicillin", result.getName());
        assertEquals(ix, result.getItem());
        assertEquals(InvestigationItemType.Antibiotic, result.getIxItemType());
        assertEquals(InvestigationItemValueType.Varchar, result.getIxItemValueType());
        assertEquals("90%", result.getCssTop());
        assertEquals(1, stubIiFacade.createCount);
        assertSame(result, stubIiFacade.createdItem);

        // Crucial for #25331: must NOT mutate shared investigation master reportItems
        assertTrue(ix.getReportItems().isEmpty(), "Investigation reportItems must not be modified during report generation");
        assertEquals(0, stubIxFacade.editCount, "Investigation master must not be edited during report generation");
    }

    @Test
    void investigationItemForAntibiotic_whenFound_returnsExistingAndDoesNotCreateOrMutate() {
        Antibiotic a = new Antibiotic();
        a.setName("Ciprofloxacin");

        Investigation ix = new Investigation();
        ix.setName("Blood Culture");

        InvestigationItem existing = new InvestigationItem();
        existing.setName("Ciprofloxacin");
        existing.setItem(ix);
        stubIiFacade.existingItem = existing;

        InvestigationItem result = patientReportBean.investigationItemForAntibiotic(a, ix);

        assertSame(existing, result);
        assertEquals(0, stubIiFacade.createCount);
        assertEquals(0, stubIxFacade.editCount);
        assertTrue(ix.getReportItems().isEmpty());
    }
}
