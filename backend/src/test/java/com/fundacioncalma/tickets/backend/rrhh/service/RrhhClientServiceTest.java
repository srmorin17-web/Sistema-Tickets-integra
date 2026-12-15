package com.fundacioncalma.tickets.backend.rrhh.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.fundacioncalma.tickets.backend.rrhh.cliente.EmpleadoInactivoException;
import com.fundacioncalma.tickets.backend.rrhh.model.Empleado;
import com.fundacioncalma.tickets.backend.rrhh.repository.EmpleadoRepository;

class RrhhClientServiceTest {

    @Test
    void obtieneSolicitanteActivoDesdeLaReplicaLocal() {
        EmpleadoRepository repository = mock(EmpleadoRepository.class);
        Empleado empleado = empleado("ACTIVO");
        when(repository.findByCorreoCorporativoNormalizado("ana@empresa.org")).thenReturn(Optional.of(empleado));
        RrhhClientService service = new RrhhClientService(repository, "ACTIVO");

        assertEquals(Optional.of(empleado), service.sincronizarSolicitante("ana@empresa.org"));
    }

    @Test
    void rechazaSolicitanteInactivoEnLaReplicaLocal() {
        EmpleadoRepository repository = mock(EmpleadoRepository.class);
        when(repository.findByCorreoCorporativoNormalizado("ana@empresa.org"))
                .thenReturn(Optional.of(empleado("INACTIVO")));
        RrhhClientService service = new RrhhClientService(repository, "ACTIVO");

        assertThrows(EmpleadoInactivoException.class, () -> service.sincronizarSolicitante("ana@empresa.org"));
    }

    private Empleado empleado(String estado) {
        return Empleado.builder()
                .id(UUID.randomUUID())
                .correoCorporativo("ana@empresa.org")
                .nombres("Ana")
                .apellidos("Pérez")
                .estadoLaboral(estado)
                .build();
    }
}
