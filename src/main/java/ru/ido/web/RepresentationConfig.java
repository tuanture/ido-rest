package ru.ido.web;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.dataformat.xml.XmlMapper;
import com.fasterxml.jackson.dataformat.xml.ser.ToXmlGenerator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.HttpOutputMessage;
import org.springframework.http.MediaType;
import org.springframework.http.converter.AbstractHttpMessageConverter;
import org.springframework.http.converter.HttpMessageNotWritableException;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.http.converter.xml.MappingJackson2XmlHttpMessageConverter;
import org.springframework.web.servlet.config.annotation.ContentNegotiationConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import ru.ido.model.BaseEntity;

import javax.xml.XMLConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.transform.Templates;
import javax.xml.transform.TransformerException;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.stream.StreamResult;
import javax.xml.transform.stream.StreamSource;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

@Configuration
public class RepresentationConfig implements WebMvcConfigurer {
    @Override
    public void configureContentNegotiation(ContentNegotiationConfigurer config) {
        config.defaultContentType(MediaType.APPLICATION_JSON)
                .favorParameter(true).useRegisteredExtensionsOnly(true)
                .mediaType("json", MediaType.APPLICATION_JSON)
                .mediaType("xml", MediaType.APPLICATION_XML)
                .mediaType("html", MediaType.TEXT_HTML);
    }

    @Bean
    MappingJackson2XmlHttpMessageConverter xmlConverter(Jackson2ObjectMapperBuilder builder) {
        XmlMapper xml = builder.createXmlMapper(true).build();
        return new MappingJackson2XmlHttpMessageConverter(xml) {
            @Override
            protected void writePrefix(JsonGenerator generator, Object value) throws IOException {
                var writer = ((ToXmlGenerator) generator).getStaxWriter();
                try {
                    writer.writeProcessingInstruction("xml-stylesheet", "type=\"text/xsl\" href=\"/ido.xsl\"");
                } catch (XMLStreamException ex) {
                    throw new IOException(ex);
                }
            }
        };
    }

    @Bean
    HtmlConverter htmlConverter(MappingJackson2XmlHttpMessageConverter xml) throws IOException, TransformerException {
        var factory = TransformerFactory.newDefaultInstance();
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_STYLESHEET, "");
        try (var source = new ClassPathResource("static/ido.xsl").getInputStream()) {
            return new HtmlConverter((XmlMapper) xml.getObjectMapper(), factory.newTemplates(new StreamSource(source)));
        }
    }

    static class HtmlConverter extends AbstractHttpMessageConverter<Object> {
        private final XmlMapper xml;
        private final Templates templates;

        HtmlConverter(XmlMapper xml, Templates templates) {
            super(StandardCharsets.UTF_8, MediaType.TEXT_HTML);
            this.xml = xml;
            this.templates = templates;
        }

        @Override
        protected boolean supports(Class<?> type) {
            return BaseEntity.class.isAssignableFrom(type) || type == ApiController.Records.class
                    || type == ApiController.ApiError.class;
        }

        @Override
        public boolean canRead(Class<?> type, MediaType mediaType) {
            return false;
        }

        @Override
        protected Object readInternal(Class<?> type, HttpInputMessage input) {
            throw new UnsupportedOperationException();
        }

        @Override
        protected void writeInternal(Object value, HttpOutputMessage output) throws IOException {
            try {
                var transformer = templates.newTransformer();
                transformer.setParameter("format", "html");
                var source = new ByteArrayInputStream(xml.writeValueAsBytes(value));
                transformer.transform(new StreamSource(source), new StreamResult(output.getBody()));
            } catch (TransformerException ex) {
                throw new HttpMessageNotWritableException("Ошибка XSL-преобразования", ex);
            }
        }
    }
}
