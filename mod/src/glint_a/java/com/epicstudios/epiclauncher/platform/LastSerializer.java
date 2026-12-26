package com.epicstudios.epiclauncher.platform;

import com.mojang.blaze3d.vertex.VertexFormat;

/** What SodiumSerializerMixin remembers. */
public record LastSerializer(VertexFormat from, VertexFormat to, Object serializer) {}
