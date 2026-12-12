package com.dgb.cloudbox.dto;

import com.dgb.cloudbox.entity.VirtualMachine;
import com.dgb.cloudbox.entity.VmStatus;
import com.dgb.cloudbox.objectmother.VirtualMachineObjectMother;
import com.dgb.cloudbox.objectmother.VmRequestObjectMother;
import com.dgb.cloudbox.objectmother.VmResponseObjectMother;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Test Virtual Machine Mapper.
 *
 * @author Iara Santos
 */

class VirtualMachineMapperTest {
    @Test
    @DisplayName("mapTo should return null when request is null")
    void mapTo_whenRequestIsNull_returnsNull() {
        // Act / Assert
        assertThat(VirtualMachineMapper.mapTo((VmRequest) null)).isNull();
    }

    @Test
    @DisplayName("mapTo should mapped field when request is valid")
    void mapTo_whenRequestIsValid_mapsAllFields() {
        // Arrange
        VmRequest request = VmRequestObjectMother.createDefault();

        // Act
        VirtualMachine result = VirtualMachineMapper.mapTo(request);

        // Assert
        assertThat(result).isNotNull();
        assertThat(result.getName()).isEqualTo(request.getName());
        assertThat(result.getCustomerId()).isEqualTo(request.getCustomerId());
        assertThat(result.getCpuCores()).isEqualTo(request.getCpuCores());
        assertThat(result.getMemoryGb()).isEqualTo(request.getMemoryGb());
        assertThat(result.getStatus()).isEqualTo(request.getStatus());
    }

    @Test
    @DisplayName("mapTo should return null when response is null")
    void mapTo_whenResponseIsNull_returnsNull() {
        // Act / Assert
        assertThat(VirtualMachineMapper.mapTo((VmResponse) null)).isNull();
    }

    @Test
    @DisplayName("mapTo should mapped field when response is valid")
    void mapTo_whenResponseIsValid_mapsAllFields() {
        // Arrange
        VmResponse response = VmResponseObjectMother.createDefault();

        // Act
        VirtualMachine result = VirtualMachineMapper.mapTo(response);

        // Assert
        assertThat(result).isNotNull();
        assertThat(result.getName()).isEqualTo(response.getName());
        assertThat(result.getCustomerId()).isEqualTo(response.getCustomerId());
        assertThat(result.getCpuCores()).isEqualTo(response.getCpuCores());
        assertThat(result.getMemoryGb()).isEqualTo(response.getMemoryGb());
        assertThat(result.getStatus()).isEqualTo(response.getStatus());
    }

    @Test
    @DisplayName("updateEntity should mapped fields when request is valid")
    void updateEntity_whenRequestIsValid_mapsAllFields() {
        // Arrange
        VmRequest request = VmRequestObjectMother.createDefault();
        VirtualMachine target = VirtualMachineObjectMother.createWithStatus(VmStatus.PROVISIONING);

        // Act
        VirtualMachineMapper.updateEntity(request, target);

        // Assert
        assertThat(target.getId()).isNotNull();
        assertThat(target.getName()).isEqualTo(request.getName());
        assertThat(target.getCustomerId()).isEqualTo(request.getCustomerId());
        assertThat(target.getCpuCores()).isEqualTo(request.getCpuCores());
        assertThat(target.getMemoryGb()).isEqualTo(request.getMemoryGb());
        assertThat(target.getStatus()).isEqualTo(request.getStatus());
    }
}