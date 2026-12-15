package com.fundacioncalma.tickets.backend.rrhh.service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.fundacioncalma.tickets.backend.rrhh.cliente.EmpleadoInactivoException;
import com.fundacioncalma.tickets.backend.rrhh.dto.EmpleadoDTO;
import com.fundacioncalma.tickets.backend.rrhh.model.Empleado;
import com.fundacioncalma.tickets.backend.rrhh.repository.EmpleadoRepository;
import com.fundacioncalma.tickets.backend.rrhh.repository.EmpleadoRepository.EmpleadoResumen;

/**
 * Lee la réplica local de empleados, mantenida asíncronamente por los eventos Kafka de RR. HH.
 */
@Service
public class RrhhClientService {

    private static final int LIMITE_MAXIMO = 50;

    private final EmpleadoRepository empleadoRepository;
    private final String estadoActivo;

    public RrhhClientService(
            EmpleadoRepository empleadoRepository,
            @Value("${rrhh.estado-activo:ACTIVO}") String estadoActivo) {
        this.empleadoRepository = empleadoRepository;
        this.estadoActivo = estadoActivo;
    }

    public Optional<Empleado> obtenerEmpleadoPorCorreo(String correo) {
        return empleadoRepository.findByCorreoCorporativoNormalizado(correo);
    }

    public Optional<Empleado> sincronizarSolicitante(String correo) {
        Optional<Empleado> empleado = obtenerEmpleadoPorCorreo(correo);
        empleado.filter(e -> !esActivo(e)).ifPresent(e -> {
            throw new EmpleadoInactivoException(correo);
        });
        return empleado;
    }

    public Optional<EmpleadoDTO> sincronizarEmpleadoPorId(UUID id) {
        Optional<Empleado> empleado = empleadoRepository.findById(id);
        empleado.filter(e -> !esActivo(e)).ifPresent(e -> {
            throw new EmpleadoInactivoException(e.getCorreoCorporativo());
        });
        return empleado.isEmpty() ? Optional.empty() : resumenLocal(id);
    }

    public Optional<EmpleadoDTO> obtenerResumen(UUID empleadoId) {
        return resumenLocal(empleadoId);
    }

    public Optional<String> obtenerCorreoLider(UUID empleadoId) {
        return empleadoRepository.findCorreoLiderByEmpleadoId(empleadoId).filter(c -> !c.isBlank());
    }

    public List<EmpleadoDTO> buscarEmpleados(String texto, Integer limite) {
        int tope = (limite == null || limite < 1) ? 20 : Math.min(limite, LIMITE_MAXIMO);
        String criterio = texto == null ? "" : texto.trim();
        return empleadoRepository.buscar(criterio, tope, estadoActivo).stream().map(this::aDto).toList();
    }

    // ----- auxiliares -----

    private Optional<EmpleadoDTO> resumenLocal(UUID id) {
        return empleadoRepository.findResumenById(id).map(this::aDto);
    }

    private boolean esActivo(Empleado e) {
        return e.getEstadoLaboral() != null && estadoActivo.equalsIgnoreCase(e.getEstadoLaboral().trim());
    }

    private EmpleadoDTO aDto(EmpleadoResumen e) {
        return new EmpleadoDTO(e.getId(), e.getNombres() + " " + e.getApellidos(), e.getCorreoCorporativo(), e.getCargo());
    }
}
