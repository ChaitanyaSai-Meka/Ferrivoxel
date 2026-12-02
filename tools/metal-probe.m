// M3 Lab: minimal real-device smoke test, not a full renderer/shader validation.
#import <Foundation/Foundation.h>
#import <Metal/Metal.h>
#include <stdio.h>
#include <stdint.h>
int main(void) {
    @autoreleasepool {
        id<MTLDevice> device = MTLCreateSystemDefaultDevice();
        if (!device) { fprintf(stderr, "No Metal device available.\n"); return 1; }
        if (!device.hasUnifiedMemory) { fprintf(stderr, "Expected an Apple Silicon unified-memory device.\n"); return 1; }
        NSError *error = nil;
        MTLCompileOptions *options = [MTLCompileOptions new];
        options.languageVersion = MTLLanguageVersion3_1;
        NSString *source = @"#include <metal_stdlib>\nusing namespace metal;\nkernel void probe(device uint *out [[buffer(0)]]) { out[0] = 42u; }";
        id<MTLLibrary> library = [device newLibraryWithSource:source options:options error:&error];
        if (!library) { fprintf(stderr, "Metal 3.1 shader failed: %s\n", error.description.UTF8String); return 1; }
        id<MTLFunction> function = [library newFunctionWithName:@"probe"];
        id<MTLComputePipelineState> pipeline = [device newComputePipelineStateWithFunction:function error:&error];
        id<MTLCommandQueue> queue = [device newCommandQueue];
        id<MTLBuffer> buffer = [device newBufferWithLength:sizeof(uint32_t) options:MTLResourceStorageModeShared];
        if (!pipeline || !queue || !buffer) { fprintf(stderr, "Metal resource/pipeline creation failed.\n"); return 1; }
        *(uint32_t *)buffer.contents = 0;
        id<MTLCommandBuffer> commands = [queue commandBuffer];
        id<MTLComputeCommandEncoder> encoder = [commands computeCommandEncoder];
        if (!commands || !encoder) { fprintf(stderr, "Metal command creation failed.\n"); return 1; }
        [encoder setComputePipelineState:pipeline];
        [encoder setBuffer:buffer offset:0 atIndex:0];
        [encoder dispatchThreads:MTLSizeMake(1,1,1) threadsPerThreadgroup:MTLSizeMake(1,1,1)];
        [encoder endEncoding]; [commands commit]; [commands waitUntilCompleted];
        if (commands.status != MTLCommandBufferStatusCompleted || *(uint32_t *)buffer.contents != 42) {
            fprintf(stderr, "Metal compute/readback failed: %s\n", commands.error.description.UTF8String); return 1;
        }
        MTLResidencySetDescriptor *descriptor = [MTLResidencySetDescriptor new];
        id<MTLResidencySet> residency = [device newResidencySetWithDescriptor:descriptor error:&error];
        printf("Metal probe passed: %s; MSL 3.1 compute/readback OK; residency sets %s\n",
            device.name.UTF8String, residency ? "available" : "unavailable (optional)");
        return 0;
    }
}
