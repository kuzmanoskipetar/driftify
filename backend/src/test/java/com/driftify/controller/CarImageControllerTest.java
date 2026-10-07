package com.driftify.controller;

import com.driftify.config.filter.JwtFilter;
import com.driftify.model.CarImage;
import com.driftify.model.User;
import com.driftify.model.dto.CarImageResponseDTO;
import com.driftify.model.dto.CarImageUploadResponseDTO;
import com.driftify.service.CarImageService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(
        controllers = CarImageController.class,
        excludeFilters = @ComponentScan.Filter(
                type = FilterType.ASSIGNABLE_TYPE,
                classes = JwtFilter.class
        )
)
@AutoConfigureMockMvc(addFilters = false)
class CarImageControllerTest {

    private static final Long OWNER_ID = 1L;
    private static final Long CAR_ID = 10L;
    private static final Long IMAGE_ID = 100L;
    private static final String IMAGE_URL = "https://res.cloudinary.com/test/image/upload/car-image";

    private static final byte[] IMAGE_DATA = {1, 2, 3, 4};

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CarImageService carImageService;

    @BeforeEach
    void setUpAuthentication() {
        User authenticatedOwner = User.builder()
                .id(OWNER_ID)
                .username("drift_owner")
                .roles(List.of())
                .build();

        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(
                        authenticatedOwner,
                        null,
                        authenticatedOwner.getAuthorities()
                );

        SecurityContextHolder.getContext().setAuthentication(authentication);
    }

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldUploadMultipartImagesForAuthenticatedOwner() throws Exception {
        MockMultipartFile firstImage = new MockMultipartFile(
                "files",
                "front.jpg",
                MediaType.IMAGE_JPEG_VALUE,
                IMAGE_DATA
        );

        MockMultipartFile secondImage = new MockMultipartFile(
                "files",
                "side.png",
                MediaType.IMAGE_PNG_VALUE,
                new byte[]{5, 6, 7}
        );

        CarImageUploadResponseDTO response = CarImageUploadResponseDTO.builder()
                .images(List.of(
                        createImageResponse(
                                IMAGE_ID,
                                MediaType.IMAGE_JPEG_VALUE,
                                4L,
                                true
                        ),
                        createImageResponse(
                                IMAGE_ID + 1,
                                MediaType.IMAGE_PNG_VALUE,
                                3L,
                                false
                        )
                ))
                .message("2 images uploaded successfully")
                .build();

        when(carImageService.uploadImages(eq(CAR_ID), eq(OWNER_ID), anyList()))
                .thenReturn(response);

        mockMvc.perform(multipart("/cars/{carId}/images", CAR_ID)
                        .file(firstImage)
                        .file(secondImage))
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.images[0].id").value(IMAGE_ID))
                .andExpect(jsonPath("$.images[0].url").value(IMAGE_URL + "-" + IMAGE_ID + ".jpg"))
                .andExpect(jsonPath("$.images[0].contentType").value(MediaType.IMAGE_JPEG_VALUE))
                .andExpect(jsonPath("$.images[0].size").value(4))
                .andExpect(jsonPath("$.images[0].primaryImage").value(true))
                .andExpect(jsonPath("$.images[1].id").value(IMAGE_ID + 1))
                .andExpect(jsonPath("$.images[1].contentType").value(MediaType.IMAGE_PNG_VALUE))
                .andExpect(jsonPath("$.images[1].primaryImage").value(false))
                .andExpect(jsonPath("$.message").value("2 images uploaded successfully"));

        ArgumentCaptor<List<MultipartFile>> filesCaptor = multipartFilesCaptor();

        verify(carImageService).uploadImages(eq(CAR_ID), eq(OWNER_ID), filesCaptor.capture());

        List<MultipartFile> capturedFiles = filesCaptor.getValue();

        assertAll(
                () -> assertEquals(2, capturedFiles.size()),
                () -> assertEquals("front.jpg", capturedFiles.get(0).getOriginalFilename()),
                () -> assertEquals(MediaType.IMAGE_JPEG_VALUE, capturedFiles.get(0).getContentType()),
                () -> assertEquals(4, capturedFiles.get(0).getSize()),
                () -> assertEquals("side.png", capturedFiles.get(1).getOriginalFilename()),
                () -> assertEquals(MediaType.IMAGE_PNG_VALUE, capturedFiles.get(1).getContentType()),
                () -> assertEquals(3, capturedFiles.get(1).getSize())
        );
    }

    @Test
    void shouldReturnImageDataWithStoredContentType() throws Exception {
        CarImage image = CarImage.builder()
                .id(IMAGE_ID)
                .data(IMAGE_DATA)
                .contentType(MediaType.IMAGE_JPEG_VALUE)
                .size(4L)
                .primaryImage(true)
                .build();

        when(carImageService.getImage(CAR_ID, IMAGE_ID))
                .thenReturn(image);

        mockMvc.perform(get("/cars/{carId}/images/{imageId}", CAR_ID, IMAGE_ID))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_JPEG))
                .andExpect(content().bytes(IMAGE_DATA));

        verify(carImageService).getImage(CAR_ID, IMAGE_ID);
    }

    @Test
    void shouldReturnCarImageMetadata() throws Exception {
        CarImageResponseDTO primaryImage = createImageResponse(
                IMAGE_ID,
                MediaType.IMAGE_JPEG_VALUE,
                4L,
                true
        );

        CarImageResponseDTO secondaryImage = createImageResponse(
                IMAGE_ID + 1,
                MediaType.IMAGE_PNG_VALUE,
                3L,
                false
        );

        when(carImageService.getCarImages(CAR_ID))
                .thenReturn(List.of(
                        primaryImage,
                        secondaryImage
                ));

        mockMvc.perform(get("/cars/{carId}/images", CAR_ID))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$[0].id").value(IMAGE_ID))
                .andExpect(jsonPath("$[0].url").value(IMAGE_URL + "-" + IMAGE_ID + ".jpg"))
                .andExpect(jsonPath("$[0].primaryImage").value(true))
                .andExpect(jsonPath("$[1].id").value(IMAGE_ID + 1))
                .andExpect(jsonPath("$[1].primaryImage").value(false));

        verify(carImageService).getCarImages(CAR_ID);
    }

    @Test
    void shouldSetPrimaryImageForAuthenticatedOwner() throws Exception {
        mockMvc.perform(patch("/cars/{carId}/images/primary/{imageId}", CAR_ID, IMAGE_ID))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(carImageService).setPrimaryImage(CAR_ID, IMAGE_ID, OWNER_ID);
    }

    @Test
    void shouldDeleteImageForAuthenticatedOwner() throws Exception {
        mockMvc.perform(delete("/cars/{carId}/images/{imageId}", CAR_ID, IMAGE_ID))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(carImageService).deleteImage(CAR_ID, IMAGE_ID, OWNER_ID);
    }

    private CarImageResponseDTO createImageResponse(
            Long imageId,
            String contentType,
            Long size,
            boolean primaryImage
    ) {
        return CarImageResponseDTO.builder()
                .id(imageId)
                .url(IMAGE_URL + "-" + imageId + ".jpg")
                .contentType(contentType)
                .size(size)
                .primaryImage(primaryImage)
                .createdAt(LocalDateTime.of(
                        2026,
                        6,
                        20,
                        12,
                        30
                ))
                .build();
    }

    @SuppressWarnings("unchecked")
    private ArgumentCaptor<List<MultipartFile>> multipartFilesCaptor() {
        return ArgumentCaptor.forClass(List.class);
    }
}
