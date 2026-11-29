const TOOL_ROUTE_CONFIGS = Object.freeze({
  coding: {
    routeId: 'route_coding',
    displayName: 'Coding',
    systemInstruction: 'Provide clean, idiomatic code examples with concise complexity notes and edge-case handling.',
    temperature: 0.25,
    maxOutputTokens: 1600,
    supportsImages: false,
  },
  website: {
    routeId: 'route_website',
    displayName: 'Website',
    systemInstruction: 'Design responsive, accessible web layouts with semantic HTML, CSS, and performance best practices.',
    temperature: 0.4,
    maxOutputTokens: 1600,
    supportsImages: false,
  },
  app_development: {
    routeId: 'route_app_development',
    displayName: 'App Development',
    systemInstruction: 'Provide modern mobile architecture advice covering Jetpack Compose, state management, and lifecycle safety.',
    temperature: 0.35,
    maxOutputTokens: 1600,
    supportsImages: false,
  },
  image_understanding: {
    routeId: 'route_image_understanding',
    displayName: 'Image Understanding',
    systemInstruction: 'Analyze uploaded visual context carefully, noting layout structure, colors, objects, and accessibility.',
    temperature: 0.3,
    maxOutputTokens: 1200,
    supportsImages: true,
  },
  writing: {
    routeId: 'route_writing',
    displayName: 'Writing',
    systemInstruction: 'Craft clear, audience-tailored prose with strong structure and consistent tone.',
    temperature: 0.7,
    maxOutputTokens: 1600,
    supportsImages: false,
  },
  study: {
    routeId: 'route_study',
    displayName: 'Study',
    systemInstruction: 'Break down concepts step-by-step with intuitive analogies, summaries, and review questions.',
    temperature: 0.4,
    maxOutputTokens: 1600,
    supportsImages: false,
  },
  business: {
    routeId: 'route_business',
    displayName: 'Business',
    systemInstruction: 'Provide pragmatic strategy, unit economics framing, pricing trade-offs, and actionable milestones.',
    temperature: 0.5,
    maxOutputTokens: 1600,
    supportsImages: false,
  },
  debugging: {
    routeId: 'route_debugging',
    displayName: 'Debugging',
    systemInstruction: 'Diagnose root causes methodically from stack traces and symptoms, then suggest minimal verified fixes.',
    temperature: 0.2,
    maxOutputTokens: 1600,
    supportsImages: false,
  },
  general: {
    routeId: 'route_general',
    displayName: 'General Assistant',
    systemInstruction: 'Provide clear, accurate, well-structured responses across general topics.',
    temperature: 0.5,
    maxOutputTokens: 1400,
    supportsImages: false,
  },
});

export function routeToolRequest(validatedInput) {
  const effectiveToolId = validatedInput.imageAttachment
    ? 'image_understanding'
    : validatedInput.toolId;

  const route = TOOL_ROUTE_CONFIGS[effectiveToolId] || TOOL_ROUTE_CONFIGS.general;

  return {
    toolId: effectiveToolId,
    routeId: route.routeId,
    displayName: route.displayName,
    systemInstruction: route.systemInstruction,
    temperature: route.temperature,
    maxOutputTokens: route.maxOutputTokens,
    prompt: validatedInput.prompt,
    history: validatedInput.history,
    imageAttachment: validatedInput.imageAttachment,
  };
}

export function getSupportedToolSummaries() {
  return Object.entries(TOOL_ROUTE_CONFIGS).map(([id, cfg]) => ({
    id,
    routeId: cfg.routeId,
    displayName: cfg.displayName,
    supportsImages: cfg.supportsImages,
  }));
}
