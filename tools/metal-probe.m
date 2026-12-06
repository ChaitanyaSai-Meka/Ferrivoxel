// M3 Lab: minimal real-device smoke test, not a full renderer/shader validation.
#import <Foundation/Foundation.h>
#import <Metal/Metal.h>
#include <stdio.h>
#include <stdint.h>
int main(int argc, const char **argv) {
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
        if (argc == 2) {
            error = nil;
            NSString *terrain = [NSString stringWithContentsOfFile:[NSString stringWithUTF8String:argv[1]]
                encoding:NSUTF8StringEncoding error:&error];
            if (!terrain) { fprintf(stderr, "%s\n", error.description.UTF8String); return 1; }
            NSString *defines = @"#define OWN_NATIVE_SHADER 1\n#define OWN_NATIVE_POST 1\n#define OWN_WETNESS 1\n#define OWN_NATIVE_SSR 1\n#define OWN_REFLECTION_CLOUDS 1\n#define OWN_NATIVE_SHADOWS 1\n#define OWN_ENTITY_SHADOWS 1\n#define OWN_WAVING 1\n#define OWN_EXACT_POS 1\n#define OWN_QREC 1\n";
            options.languageVersion = MTLLanguageVersion3_0;
            options.mathMode = MTLMathModeFast;
            error = nil;
            id<MTLLibrary> enabled = [device newLibraryWithSource:[defines stringByAppendingString:terrain] options:options error:&error];
            if (error) fprintf(stderr, "Native terrain MSL diagnostic: %s\n", error.description.UTF8String);
            if (!enabled) return 1;
            id<MTLFunction> postVertex = [enabled newFunctionWithName:@"own_post_vs"];
            for (NSString *name in @[@"own_post_prefilter", @"own_post_down", @"own_post_up", @"own_post_cloud_field", @"own_post_composite"]) {
                BOOL composite = [name isEqualToString:@"own_post_composite"];
                for (int variant = 0; variant < (composite ? 10 : 1); variant++) {
                    MTLFunctionConstantValues *constants = [MTLFunctionConstantValues new];
                    bool bloom = (variant & 1) != 0, clouds = variant == 4 || variant == 5 || variant >= 8;
                    bool atmosphere = variant >= 2, rays = variant >= 6;
                    if (composite) {
                        [constants setConstantValue:&bloom type:MTLDataTypeBool atIndex:40];
                        [constants setConstantValue:&clouds type:MTLDataTypeBool atIndex:41];
                        [constants setConstantValue:&atmosphere type:MTLDataTypeBool atIndex:42];
                        [constants setConstantValue:&rays type:MTLDataTypeBool atIndex:43];
                    }
                    error = nil;
                    MTLRenderPipelineDescriptor *post = [MTLRenderPipelineDescriptor new];
                    post.vertexFunction = postVertex;
                    post.fragmentFunction = [enabled newFunctionWithName:name constantValues:constants error:&error];
                    post.colorAttachments[0].pixelFormat = composite ? MTLPixelFormatRGBA8Unorm : MTLPixelFormatRG11B10Float;
                    if ([name isEqualToString:@"own_post_up"]) {
                        post.colorAttachments[0].blendingEnabled = YES;
                        post.colorAttachments[0].destinationRGBBlendFactor = MTLBlendFactorSourceAlpha;
                    }
                    if (!post.fragmentFunction || ![device newRenderPipelineStateWithDescriptor:post error:&error]) {
                        fprintf(stderr, "%s: %s\n", name.UTF8String, error.description.UTF8String); return 1;
                    }
                    if (error) fprintf(stderr, "%s: %s\n", name.UTF8String, error.description.UTF8String);
                }
            }
            for (int variant = 0; variant < 2; variant++) {
                bool clouds = variant != 0;
                MTLFunctionConstantValues *constants = [MTLFunctionConstantValues new];
                [constants setConstantValue:&clouds type:MTLDataTypeBool atIndex:41];
                error = nil;
                MTLRenderPipelineDescriptor *sky = [MTLRenderPipelineDescriptor new];
                sky.vertexFunction = [enabled newFunctionWithName:@"own_post_sky_vs"];
                sky.fragmentFunction = [enabled newFunctionWithName:@"own_post_sky" constantValues:constants error:&error];
                sky.colorAttachments[0].pixelFormat = MTLPixelFormatRGBA8Unorm;
                sky.depthAttachmentPixelFormat = MTLPixelFormatDepth32Float;
                if (!sky.fragmentFunction || ![device newRenderPipelineStateWithDescriptor:sky error:&error]) {
                    fprintf(stderr, "own_post_sky: %s\n", error.description.UTF8String); return 1;
                }
                if (error) fprintf(stderr, "own_post_sky: %s\n", error.description.UTF8String);
            }
            MTLRenderPipelineDescriptor *entity = [MTLRenderPipelineDescriptor new];
            entity.vertexFunction = [enabled newFunctionWithName:@"own_entity_shadow_vs"];
            entity.fragmentFunction = [enabled newFunctionWithName:@"own_entity_shadow_fs"];
            entity.depthAttachmentPixelFormat = MTLPixelFormatDepth32Float;
            error = nil;
            if (!entity.vertexFunction || !entity.fragmentFunction || ![device newRenderPipelineStateWithDescriptor:entity error:&error]) {
                fprintf(stderr, "Entity shadow pipeline: %s\n", error.description.UTF8String); return 1;
            }
            if (error) fprintf(stderr, "Entity shadow pipeline: %s\n", error.description.UTF8String);
            MTLFunctionConstantValues *water = [MTLFunctionConstantValues new];
            bool cutout = true, sampledLevel = false;
            float limit = 0.1f;
            [water setConstantValue:&cutout type:MTLDataTypeBool atIndex:0];
            [water setConstantValue:&limit type:MTLDataTypeFloat atIndex:5];
            [water setConstantValue:&sampledLevel type:MTLDataTypeBool atIndex:6];
            error = nil;
            if (![enabled newFunctionWithName:@"own_fs" constantValues:water error:&error]) {
                fprintf(stderr, "SSR water variant: %s\n", error.description.UTF8String); return 1;
            }
            if (error) fprintf(stderr, "SSR water variant: %s\n", error.description.UTF8String);
            puts("PASS: terrain, SSR water, shadow and post MSL compile (bloom and cloud variants)");
        }
        return 0;
    }
}
