package com.beykent.servisrandevu.service;

import com.beykent.servisrandevu.entity.Mechanic;
import com.beykent.servisrandevu.enums.AppointmentStatus;
import com.beykent.servisrandevu.exception.BusinessRuleException;
import com.beykent.servisrandevu.exception.ResourceNotFoundException;
import com.beykent.servisrandevu.mapper.MechanicMapper;
import com.beykent.servisrandevu.repository.MechanicRepository;
import com.beykent.servisrandevu.repository.ServiceAppointmentRepository;
import com.beykent.servisrandevu.service.impl.MechanicServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

/**
 * Usta is mantigi birim testleri - ozellikle silmede atama kaldirma davranisi.
 */
@ExtendWith(MockitoExtension.class)
class MechanicServiceImplTest {

    @Mock
    private MechanicRepository mechanicRepository;
    @Mock
    private ServiceAppointmentRepository appointmentRepository;
    @Spy
    private MechanicMapper mechanicMapper = new MechanicMapper();

    @InjectMocks
    private MechanicServiceImpl service;

    @Test
    @DisplayName("delete: once randevulardaki atamayi kaldirir, sonra ustayi siler (FK ihlali olmaz)")
    void delete_unassignsThenDeletes() {
        Mechanic mechanic = Mechanic.builder().id(2L).firstName("Ali").lastName("Sahin").build();
        when(mechanicRepository.findById(2L)).thenReturn(Optional.of(mechanic));

        service.delete(2L);

        // Sira onemli: once unassign, sonra delete
        InOrder inOrder = inOrder(appointmentRepository, mechanicRepository);
        inOrder.verify(appointmentRepository).unassignMechanic(2L);
        inOrder.verify(mechanicRepository).delete(mechanic);
    }

    @Test
    @DisplayName("delete: devam eden isi olan usta silinemez")
    void delete_blockedWhileWorking() {
        Mechanic mechanic = Mechanic.builder().id(2L).firstName("Ali").lastName("Sahin").build();
        when(mechanicRepository.findById(2L)).thenReturn(Optional.of(mechanic));
        when(appointmentRepository.existsByMechanicIdAndStatus(2L, AppointmentStatus.DEVAM_EDIYOR)).thenReturn(true);

        assertThatThrownBy(() -> service.delete(2L)).isInstanceOf(BusinessRuleException.class);
        verify(mechanicRepository, never()).delete(any(Mechanic.class));
    }

    @Test
    @DisplayName("delete: var olmayan usta ResourceNotFoundException firlatir")
    void delete_notFound() {
        when(mechanicRepository.findById(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.delete(99L))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(appointmentRepository, never()).unassignMechanic(anyLong());
    }
}
