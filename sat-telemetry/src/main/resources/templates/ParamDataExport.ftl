<table style="table-layout: auto;">
    <tbody>
    <#list data as item>
        <tr>
            <#list item as subItem>
                <td string style="text-align: center;word-break: break-word;">${subItem}</td>
            </#list>
        </tr>
    </#list>
    </tbody>
</table>
